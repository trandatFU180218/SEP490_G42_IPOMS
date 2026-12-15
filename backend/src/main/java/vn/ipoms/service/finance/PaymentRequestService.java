package vn.ipoms.service.finance;

import vn.ipoms.dto.request.finance.CancelPaymentRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;

public interface PaymentRequestService {
    PaymentRequestCreatedResponse createPaymentRequest(CreatePaymentRequest request);

    PaymentRequestResponse cancelPaymentRequest(Long id, CancelPaymentRequest request);

    PaymentRequestDetailResponse submitEvidence(Long id, List<MultipartFile> files);

    PaymentRequestPageResponse getRequests(PaymentRequestFilter filter, Pageable pageable);
    PaymentRequestResponse getRequest(Long id);

    /** Receipt file of a payment request (UC-AC-09), readable by whoever may open the request. */
    EvidenceContent loadEvidence(Long id, Long fileId);

    record EvidenceContent(org.springframework.core.io.Resource content, String name, String mediaType) { }
    PaymentAllocationPreview preview(Long id, BigDecimal actualAmount);
    PaymentRequestResponse confirm(Long id, ConfirmPaymentRequest request);
    PaymentRequestResponse reject(Long id, RejectPaymentRequest request);
    Optional<BankAccount> findFactoryBankAccount();

    byte[] export(PaymentRequestFilter filter);
}
