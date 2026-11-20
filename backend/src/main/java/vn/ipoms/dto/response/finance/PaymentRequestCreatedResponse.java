package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;

import vn.ipoms.entity.enums.PaymentRequestStatus;

/** Result of creating a payment request and its bank transfer instructions. */
public record PaymentRequestCreatedResponse(
        Long id,
        String requestCode,
        BigDecimal amount,
        PaymentRequestStatus status,
        String transferContent,
        BankAccount bankAccount) {

    public record BankAccount(
            String bankName,
            String accountNumber,
            String accountHolder) {
    }
}
