package vn.ipoms.controller.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.AppConstants;

/** RX orders (UC-DE-01). Data scope and the rules of each role are applied in RxOrderService. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
public class RxOrderController {

    private final RxOrderService rxOrderService;

    /** Saves and submits a new order in one call; 422 when a confirmation is still required. */
    @PostMapping("/submit")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES')")
    public ApiResponse<SubmitRxOrderResponse> submit(@Valid @RequestBody SubmitRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.submit(request));
    }
}
