package vn.ipoms.service.account;

import java.util.Optional;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.AccountActionRequest;
import vn.ipoms.dto.request.account.AssignRolesRequest;
import vn.ipoms.dto.request.account.CreateUserRequest;
import vn.ipoms.dto.request.account.UpdateUserRequest;
import vn.ipoms.dto.request.account.UserFilter;
import vn.ipoms.dto.response.account.ResetPasswordResponse;
import vn.ipoms.dto.response.account.UserResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;

public interface UserAccountService {

    /** Checks whether a login account already uses this email, ignoring case. */
    boolean existsByEmail(String email);

    /** Finds the login name of an account referenced as the creator of a record. */
    Optional<String> findUsernameById(Long userId);

    /** Finds the active employee linked to the given login account. */
    Optional<Employee> findActiveEmployeeByUserId(Long userId);

    /** Creates the dealer's head-office account and assigns the DEALER role. */
    User createDealerHeadOfficeAccount(
            String username,
            String email,
            String phone,
            String temporaryPassword,
            boolean pendingApproval,
            Long createdBy);

    /** Creates a branch login account and assigns the BRANCH role. */
    User createBranchAccount(
            String username,
            String email,
            String phone,
            String temporaryPassword,
            boolean pendingApproval,
            Long createdBy);

    PageResponse<UserResponse> getUsers(UserFilter filter, Pageable pageable);

    UserResponse getUser(Long id);

    vn.ipoms.dto.response.account.CreatedUserResponse createUser(CreateUserRequest request);

    UserResponse updateUser(Long id, UpdateUserRequest request);

    UserResponse assignRoles(Long id, AssignRolesRequest request);

    UserResponse activate(Long id, AccountActionRequest request);

    UserResponse deactivate(Long id, AccountActionRequest request);

    ResetPasswordResponse resetPassword(Long id, AccountActionRequest request);

    vn.ipoms.dto.response.account.ResetPinResponse resetPin(Long id, AccountActionRequest request);
}
