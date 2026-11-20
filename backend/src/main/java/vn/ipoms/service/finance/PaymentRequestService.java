package vn.ipoms.service.finance;

import java.math.BigDecimal;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;

public interface PaymentRequestService {
    PaymentRequestPageResponse getRequests(PaymentRequestFilter filter, Pageable pageable);
    PaymentRequestResponse getRequest(Long id);
    PaymentAllocationPreview preview(Long id, BigDecimal actualAmount);
    PaymentRequestResponse confirm(Long id, ConfirmPaymentRequest request);
    PaymentRequestResponse reject(Long id, RejectPaymentRequest request);
    byte[] export(PaymentRequestFilter filter);
}
