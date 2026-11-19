package vn.ipoms.service.account;

import java.util.Optional;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;

public interface UserAccountService {

    /** Checks whether a login account already uses this email, ignoring case. */
    boolean existsByEmail(String email);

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
}
