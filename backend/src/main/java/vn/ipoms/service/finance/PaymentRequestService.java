package vn.ipoms.service.finance;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;

public interface PaymentRequestService {

    /** Creates a payment request for an active dealer assigned to the signed-in Sales user. */
    PaymentRequestCreatedResponse createPaymentRequest(CreatePaymentRequest request);

    /** Lists payment requests for dealers currently assigned to the signed-in Sales user. */
    PaymentRequestPageResponse listForSales(PaymentRequestFilter filter, Pageable pageable);

    /** Returns a payment request for a dealer currently assigned to the signed-in Sales user. */
    PaymentRequestDetailResponse getDetailForSales(Long paymentRequestId);

    /** Submits receipt files for a payment request within the signed-in Sales user's scope. */
    PaymentRequestDetailResponse submitEvidence(Long paymentRequestId, List<MultipartFile> files);

    /** Returns the factory bank account when all transfer settings are configured. */
    Optional<BankAccount> findFactoryBankAccount();
}
