package vn.ipoms.controller.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.catalog.SaveTechnicalLimitRequest;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.TechnicalLimitService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@RestController
@RequestMapping({AppConstants.API_V1 + "/technical-limits",
        AppConstants.API_V1 + "/catalog/technical-limits"})
@RequiredArgsConstructor
@Validated
public class TechnicalLimitController {

    private final TechnicalLimitService service;

    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES') or hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<List<TechnicalLimitResponse>> getAll() {
        return ApiResponse.ok(SecurityUtils.hasAuthority("CATALOG_MANAGE")
                ? service.getAll() : service.getActiveLimits());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<TechnicalLimitResponse> create(
            @Valid @RequestBody SaveTechnicalLimitRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<TechnicalLimitResponse> update(
            @PathVariable Long id, @Valid @RequestBody SaveTechnicalLimitRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<Void> deactivate(
            @PathVariable Long id,
            @RequestParam @NotNull Integer version,
            @RequestParam @NotBlank @Size(max = 500) String reason) {
        service.deactivate(id, version, reason);
        return ApiResponse.message("Technical limit deactivated successfully.");
    }
}
