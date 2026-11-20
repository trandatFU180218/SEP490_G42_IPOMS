package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest;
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
@Validated
public class AdditionalServiceController {

    private final AdditionalServiceService additionalServiceService;

    @GetMapping
    public ApiResponse<List<AdditionalServiceResponse>> getAdditionalServices(
            @RequestParam(required = false) Long lensProductId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.ok(additionalServiceService.getAdditionalServices(lensProductId, includeInactive));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<AdditionalServiceResponse> create(
            @Valid @RequestBody SaveAdditionalServiceRequest request) {
        return ApiResponse.ok(additionalServiceService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<AdditionalServiceResponse> update(
            @PathVariable Long id, @Valid @RequestBody SaveAdditionalServiceRequest request) {
        return ApiResponse.ok(additionalServiceService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<Void> deactivate(
            @PathVariable Long id,
            @RequestParam @NotNull Integer version,
            @RequestParam @NotBlank @Size(max = 500) String reason) {
        additionalServiceService.deactivate(id, version, reason);
        return ApiResponse.message("Additional service deactivated successfully.");
    }
}
