package vn.ipoms.service.account;

public interface AccountSetupService {

    /** Issues a one-time token for an active account awaiting password setup. */
    String issueSetupToken(Long userId);

    /** Consumes a valid setup token and sets the account password. */
    void setInitialPassword(String token, String newPassword);
}
