package vn.ipoms.service.account.impl;

import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.service.account.UserAccountService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserAccountServiceImpl implements UserAccountService {

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email).isPresent();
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
        Role role = roleRepository.findById(RoleCode.DEALER.getId())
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
}
