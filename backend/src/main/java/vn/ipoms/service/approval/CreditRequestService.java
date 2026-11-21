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
    CreditRequestResponse approve(Long id, ApproveCreditRequest request);
    CreditRequestResponse reject(Long id, RejectRequest request);
}
