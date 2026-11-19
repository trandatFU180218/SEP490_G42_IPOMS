package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.service.catalog.TechnicalLimitService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/catalog/technical-limits")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES')")
public class TechnicalLimitController {

    private final TechnicalLimitService technicalLimitService;

    @GetMapping
    public ApiResponse<List<TechnicalLimitResponse>> getTechnicalLimits() {
        return ApiResponse.ok(technicalLimitService.getActiveLimits());
    }
}
