package vn.ipoms.dto.request.warranty;

/**
 * Body of POST /warranty-requests/{id}/old-lens/sent-back and /old-lens/received (UC-CS-06 step 9.1).
 * {@code version} is the request version shown on the form; when it is sent and no longer matches, the server
 * answers 409 STALE_DATA. It is optional so that older clients that send no body keep working.
 */
public record OldLensStatusRequest(Integer version) {
}
