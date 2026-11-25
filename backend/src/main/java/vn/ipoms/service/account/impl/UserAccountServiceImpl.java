package vn.ipoms.service.account.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.AccountActionRequest;
import vn.ipoms.dto.request.account.AssignRolesRequest;
import vn.ipoms.dto.request.account.CreateUserRequest;
import vn.ipoms.dto.request.account.UpdateUserRequest;
import vn.ipoms.dto.request.account.UserFilter;
import vn.ipoms.dto.response.account.RoleResponse;
import vn.ipoms.dto.response.account.UserResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.mapper.account.RoleMapper;
import vn.ipoms.mapper.account.UserAccountMapper;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.account.UserSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.UserAccountService;
import vn.ipoms.util.DateTimeUtils;

import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserAccountServiceImpl implements UserAccountService {

    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final int PIN_LENGTH = 4;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final UserAccountMapper userAccountMapper;
    private final RoleMapper roleMapper;

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email).isPresent();
    }

    @Override
    public Optional<String> findUsernameById(Long userId) {
        return userRepository.findById(userId).map(User::getUsername);
    }

    @Override
    public Optional<Employee> findActiveEmployeeByUserId(Long userId) {
        return employeeRepository.findByUserId(userId)
                .filter(employee -> employee.getStatus() == ActiveStatus.ACTIVE);
    }

    @Override
    @Transactional
    public User createDealerHeadOfficeAccount(
            String username,
            String email,
            String phone,
            String temporaryPassword,
            boolean pendingApproval,
            Long createdBy) {
        return createAccount(
                username, email, phone, temporaryPassword, pendingApproval, createdBy, RoleCode.DEALER);
    }

    @Override
    @Transactional
    public User createBranchAccount(
            String username,
            String email,
            String phone,
            String temporaryPassword,
            boolean pendingApproval,
            Long createdBy) {
        return createAccount(
                username, email, phone, temporaryPassword, pendingApproval, createdBy, RoleCode.BRANCH);
    }

    private User createAccount(
            String username,
            String email,
            String phone,
            String temporaryPassword,
            boolean pendingApproval,
            Long createdBy,
            RoleCode roleCode) {
        Role role = roleRepository.findById(roleCode.getId())
                .filter(Role::isActive)
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));

        User user = userRepository.save(User.builder()
                .username(username)
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(temporaryPassword))
                .status(pendingApproval ? UserAccountStatus.LOCKED : UserAccountStatus.ACTIVE)
                .mustChangePassword(true)
                .createdBy(createdBy)
                .build());

        user.addRole(role, userRepository.getReferenceById(createdBy));
        return user;
    }

    @Override
    public PageResponse<UserResponse> getUsers(UserFilter filter, Pageable pageable) {
        Specification<User> spec = Specification.where(UserSpecification.notDeleted())
                .and(UserSpecification.internalEmployeeOnly())
                .and(UserSpecification.keyword(filter.getKeyword()))
                .and(UserSpecification.status(filter.getStatus()))
                .and(UserSpecification.role(filter.getRoleId()));
        Page<User> users = userRepository.findAll(spec, pageable);
        return PageResponse.from(users, this::toResponse);
    }

    @Override
    public UserResponse getUser(Long id) {
        return toResponse(getInternalUser(id));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "User", reasonArgument = 0, reasonRequired = false)
    public vn.ipoms.dto.response.account.CreatedUserResponse createUser(CreateUserRequest request) {
        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(ResourceNotFoundException::new);
        if (employee.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(ErrorCode.EMPLOYEE_INACTIVE);
        }
        if (employee.getUser() != null) {
            throw new AppException(ErrorCode.EMPLOYEE_ACCOUNT_EXISTS);
        }

        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        ensureUnique(username, email, null);
        List<Role> roles = validatedInternalRoles(request.getRoleIds());
        String temporaryPassword = generateSecret(12, PASSWORD_CHARS);
        Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        User actor = actorId == null ? null : userRepository.getReferenceById(actorId);

        User user = userAccountMapper.toEntity(request);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setEmail(email);
        user.setPhone(trimToNull(request.getPhone()));
        user.setStatus(UserAccountStatus.ACTIVE);
        user.setMustChangePassword(true);
        user.setFailedLoginCount(0);
        user.setAuthValidAfter(sessionCutoff());
        user.setCreatedBy(actorId);
        user.setUpdatedBy(actorId);

        userRepository.saveAndFlush(user);
        assignNewRoles(user, roles, actor);
        employee.setUser(user);
        String pin = generateSecret(PIN_LENGTH, "0123456789");
        employee.setPinHash(passwordEncoder.encode(pin));
        employee.setUpdatedBy(actorId);
        employeeRepository.saveAndFlush(employee);
        userRepository.saveAndFlush(user);
        sendCredentialAfterCommit(email, "IPOMS temporary password",
                "Your IPOMS account " + username + " has been created. Temporary password: "
                        + temporaryPassword + ". Change it immediately after signing in.");
        return new vn.ipoms.dto.response.account.CreatedUserResponse(toResponse(user), pin);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "User", reasonArgument = 1, reasonRequired = false)
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        ensureUnique(user.getUsername(), email, id);
        userAccountMapper.updateEntity(request, user);
        user.setEmail(email);
        user.setPhone(trimToNull(request.getPhone()));
        user.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        userRepository.saveAndFlush(user);
        return toResponse(user);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.ASSIGN, entity = "UserRole", reasonArgument = 1, reasonRequired = false)
    public UserResponse assignRoles(Long id, AssignRolesRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        List<Role> roles = validatedInternalRoles(request.getRoleIds());
        protectLastAdmin(user, roles.stream().anyMatch(this::isAdministratorRole));
        Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        User actor = actorId == null ? null : userRepository.getReferenceById(actorId);
        Map<Long, UserRole> current = user.getUserRoles().stream()
                .collect(Collectors.toMap(ur -> ur.getRole().getId(), Function.identity()));
        Set<Long> requested = roles.stream().map(Role::getId).collect(Collectors.toSet());

        user.getUserRoles().removeIf(ur -> !requested.contains(ur.getRole().getId()));
        for (Role role : roles) {
            if (!current.containsKey(role.getId())) {
                user.getUserRoles().add(UserRole.builder()
                        .id(new UserRoleId(user.getId(), role.getId()))
                        .user(user)
                        .role(role)
                        .assignedBy(actor)
                        .build());
            }
        }
        user.setAuthValidAfter(sessionCutoff());
        user.setUpdatedBy(actorId);
        userRepository.saveAndFlush(user);
        return toResponse(user);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.ACTIVATE, entity = "User", reasonArgument = 1, reasonRequired = false)
    public UserResponse activate(Long id, AccountActionRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        Employee employee = employeeRepository.findByUserId(id)
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ACCOUNT_REQUIRED));
        if (employee.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(ErrorCode.EMPLOYEE_INACTIVE);
        }
        user.setStatus(UserAccountStatus.ACTIVE);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setAuthValidAfter(sessionCutoff());
        user.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        userRepository.saveAndFlush(user);
        return toResponse(user);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.DEACTIVATE, entity = "User", reasonArgument = 1, reasonRequired = false)
    public UserResponse deactivate(Long id, AccountActionRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        protectLastAdmin(user, false);
        user.setStatus(UserAccountStatus.INACTIVE);
        user.setAuthValidAfter(sessionCutoff());
        user.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        userRepository.saveAndFlush(user);
        return toResponse(user);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.RESET, entity = "UserPassword", reasonArgument = 1, reasonRequired = false)
    public void resetPassword(Long id, AccountActionRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        String temporaryPassword = generateSecret(12, PASSWORD_CHARS);
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setAuthValidAfter(sessionCutoff());
        user.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        userRepository.saveAndFlush(user);
        sendCredentialAfterCommit(user.getEmail(), "IPOMS password reset",
                "Your temporary IPOMS password is: " + temporaryPassword
                        + ". Change it immediately after signing in.");
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.RESET, entity = "EmployeePin", reasonArgument = 1, reasonRequired = false)
    public vn.ipoms.dto.response.account.ResetPinResponse resetPin(Long id, AccountActionRequest request) {
        User user = getInternalUser(id);
        checkVersion(user, request.getVersion());
        Employee employee = employeeRepository.findByUserId(id)
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ACCOUNT_REQUIRED));
        String temporaryPin = generateSecret(PIN_LENGTH, "0123456789");
        Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        employee.setPinHash(passwordEncoder.encode(temporaryPin));
        employee.setUpdatedBy(actorId);
        user.setStationAuthValidAfter(sessionCutoff());
        user.setUpdatedBy(actorId);
        employeeRepository.saveAndFlush(employee);
        userRepository.saveAndFlush(user);
        return new vn.ipoms.dto.response.account.ResetPinResponse(employee.getEmployeeCode(), temporaryPin);
    }

    private User getInternalUser(Long id) {
        User user = userRepository.findById(id).filter(u -> u.getDeletedAt() == null)
                .orElseThrow(ResourceNotFoundException::new);
        if (!employeeRepository.existsByUserId(id)) {
            throw new AppException(ErrorCode.INTERNAL_ACCOUNT_REQUIRED);
        }
        return user;
    }

    private List<Role> validatedInternalRoles(Set<Long> ids) {
        List<Role> roles = ids.stream().map(id -> roleRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_INTERNAL_ROLE))).toList();
        boolean invalid = roles.stream().anyMatch(role -> !role.isActive()
                || effectiveBaseId(role).equals(RoleCode.DEALER.getId())
                || effectiveBaseId(role).equals(RoleCode.BRANCH.getId()));
        if (invalid) {
            throw new AppException(ErrorCode.INVALID_INTERNAL_ROLE);
        }
        return roles;
    }

    private Long effectiveBaseId(Role role) {
        if (role.isDefaultRole()) {
            return role.getId();
        }
        if (role.getBaseRole() == null) {
            throw new AppException(ErrorCode.INVALID_INTERNAL_ROLE);
        }
        return role.getBaseRole().getId();
    }

    private boolean isAdministratorRole(Role role) {
        return effectiveBaseId(role).equals(RoleCode.ADMIN.getId());
    }

    private void protectLastAdmin(User user, boolean remainsAdmin) {
        boolean currentlyAdmin = user.getUserRoles().stream().map(UserRole::getRole)
                .anyMatch(this::isAdministratorRole);
        if (user.getStatus() == UserAccountStatus.ACTIVE && currentlyAdmin && !remainsAdmin
                && userRepository.countActiveUsersWithBaseRole(UserAccountStatus.ACTIVE,
                RoleCode.ADMIN.getId()) <= 1) {
            throw new AppException(ErrorCode.LAST_ADMIN_PROTECTED);
        }
    }

    private void assignNewRoles(User user, List<Role> roles, User actor) {
        for (Role role : roles) {
            user.getUserRoles().add(UserRole.builder()
                    .id(new UserRoleId(user.getId(), role.getId()))
                    .user(user)
                    .role(role)
                    .assignedBy(actor)
                    .build());
        }
    }

    private void ensureUnique(String username, String email, Long id) {
        if (id == null && userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("username", username);
        }
        boolean duplicateEmail = id == null
                ? userRepository.existsByEmailIgnoreCase(email)
                : userRepository.existsByEmailIgnoreCaseAndIdNot(email, id);
        if (duplicateEmail) {
            throw new DuplicateResourceException("email", email);
        }
    }

    private void checkVersion(User user, Integer expectedVersion) {
        if (expectedVersion == null || !expectedVersion.equals(user.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
    }

    private UserResponse toResponse(User user) {
        Employee employee = employeeRepository.findByUserId(user.getId()).orElse(null);
        List<RoleResponse> roles = user.getUserRoles().stream().map(UserRole::getRole)
                .sorted(java.util.Comparator.comparing(Role::getName))
                .map(roleMapper::toResponse).toList();
        return userAccountMapper.toResponse(user, employee, roles);
    }

    private String generateSecret(int length, String alphabet) {
        StringBuilder secret = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            secret.append(alphabet.charAt(SECURE_RANDOM.nextInt(alphabet.length())));
        }
        return secret.toString();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** JWT NumericDate uses whole seconds; use the same precision for deterministic comparison. */
    private java.time.LocalDateTime sessionCutoff() {
        return DateTimeUtils.now().withNano(0);
    }

    private void sendCredentialAfterCommit(String to, String subject, String body) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emailService.send(to, subject, body, false);
                }
            });
        } else {
            emailService.send(to, subject, body, false);
        }
    }
}
