package vn.ipoms.service.approval;

/**
 * Persists the terminal CLOSED state before the caller returns a state-changed conflict.
 * A separate service is required so the close operation can commit independently from
 * the review transaction that intentionally ends with an exception.
 */
public interface StaleRequestCloser {
    void closeCreditRequest(Long id);

    void closeApprovalRequest(Long id);
}
