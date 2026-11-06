package vn.ipoms.controller.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.AppConstants;

/** Who may place an order depends on the account's data scope, so it is checked in the service. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
public class RxOrderController {

    private final RxOrderService rxOrderService;

    @PostMapping
    public ApiResponse<RxOrderResponse> createDraft(@Valid @RequestBody SaveRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.createDraft(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<RxOrderResponse> updateDraft(@PathVariable Long id,
                                                    @Valid @RequestBody SaveRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.updateDraft(id, request));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<RxOrderResponse> submit(@PathVariable Long id,
                                               @Valid @RequestBody SubmitRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.submit(id, request));
    }
}
