package vn.ipoms.service.approval;

import vn.ipoms.dto.request.approval.CreateCreditLimitRequest;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.approval.ApproveCreditRequest;
import vn.ipoms.dto.request.approval.CreditRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.response.approval.CreditRequestResponse;
import vn.ipoms.dto.response.approval.CreditRequestPageResponse;

public interface CreditRequestService {
    CreditRequestPageResponse getRequests(CreditRequestFilter filter, Pageable pageable);
    CreditRequestResponse createCreditLimitRequest(CreateCreditLimitRequest request);
    CreditRequestResponse getRequest(Long id);

    /** Attachment of a credit request (UC-AC-06), readable by whoever may open the request; never by a dealer. */
    AttachmentContent loadAttachment(Long id, Long fileId);

    record AttachmentContent(org.springframework.core.io.Resource content, String name, String mediaType) { }
    CreditRequestResponse approve(Long id, ApproveCreditRequest request);
    CreditRequestResponse reject(Long id, RejectRequest request);
}
