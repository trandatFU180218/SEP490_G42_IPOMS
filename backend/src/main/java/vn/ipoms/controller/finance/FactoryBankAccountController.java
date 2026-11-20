package vn.ipoms.controller.finance;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/settings/factory-bank-account")
@RequiredArgsConstructor
public class FactoryBankAccountController {

    private final PaymentRequestService paymentRequestService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'ACCOUNTANT')")
    public ApiResponse<BankAccount> getFactoryBankAccount() {
        return ApiResponse.ok(paymentRequestService.findFactoryBankAccount().orElse(null));
    }
}
