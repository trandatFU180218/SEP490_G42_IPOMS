package vn.ipoms.controller.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

@Tag(name = "Technical Limits", description = "Technical limits for lens orders. Served under `/technical-limits` and `/catalog/technical-limits`.")
@RestController
@RequestMapping({AppConstants.API_V1 + "/technical-limits",
        AppConstants.API_V1 + "/catalog/technical-limits"})
@RequiredArgsConstructor
@Validated
public class TechnicalLimitController {

    private final TechnicalLimitService service;

    @Operation(summary = "List technical limits",
            description = "Callers with `CATALOG_MANAGE` get all limits; other allowed callers get active limits only.")
    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES') or hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<List<TechnicalLimitResponse>> getAll() {
        return ApiResponse.ok(SecurityUtils.hasAuthority("CATALOG_MANAGE")
                ? service.getAll() : service.getActiveLimits());
    }

    @Operation(summary = "Create a technical limit")
    @PostMapping
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<TechnicalLimitResponse> create(
            @Valid @RequestBody SaveTechnicalLimitRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @Operation(summary = "Update a technical limit")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<TechnicalLimitResponse> update(
            @PathVariable Long id, @Valid @RequestBody SaveTechnicalLimitRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @Operation(summary = "Deactivate a technical limit",
            description = "`version` is required for optimistic locking; `reason` is optional (max 500 characters).")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<Void> deactivate(
            @PathVariable Long id,
            @RequestParam @NotNull Integer version,
            @RequestParam(required = false) @Size(max = 500) String reason) {
        service.deactivate(id, version, reason);
        return ApiResponse.message("Technical limit deactivated successfully.");
    }
}
