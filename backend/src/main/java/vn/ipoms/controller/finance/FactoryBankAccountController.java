package vn.ipoms.controller.finance;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Factory Bank Account", description = "Bank account that receives dealer payments")
@RestController
@RequestMapping(AppConstants.API_V1 + "/settings/factory-bank-account")
@RequiredArgsConstructor
public class FactoryBankAccountController {

    private final PaymentRequestService paymentRequestService;

    @Operation(summary = "Get the factory bank account",
            description = "`data` is null when no account is configured.")
    @GetMapping
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'ACCOUNTANT')")
    public ApiResponse<BankAccount> getFactoryBankAccount() {
        return ApiResponse.ok(paymentRequestService.findFactoryBankAccount().orElse(null));
    }
}
