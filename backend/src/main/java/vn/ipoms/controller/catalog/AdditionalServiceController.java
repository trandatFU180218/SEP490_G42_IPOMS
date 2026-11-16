package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.service.catalog.AdditionalServiceService;
import vn.ipoms.util.AppConstants;

/** Any signed-in user. The order form sends lensProductId each time the user picks a lens. */
@RestController
@RequestMapping({AppConstants.API_V1 + "/additional-services", AppConstants.API_V1 + "/catalog/additional-services"})
@RequiredArgsConstructor
public class AdditionalServiceController {

    private final AdditionalServiceService additionalServiceService;

    @GetMapping
    public ApiResponse<List<AdditionalServiceResponse>> getAdditionalServices(
            @RequestParam(required = false) Long lensProductId) {
        return ApiResponse.ok(additionalServiceService.getAdditionalServices(lensProductId));
    }
}
