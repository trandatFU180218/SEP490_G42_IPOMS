package vn.ipoms.controller.production;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.production.SaveProductionStepRequest;
import vn.ipoms.dto.response.production.ProductionStageResponse;
import vn.ipoms.dto.response.production.ProductionStepResponse;
import vn.ipoms.service.production.ProductionConfigService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Production Configuration", description = "Production stages and the steps within them")
@RestController
@RequestMapping(AppConstants.API_V1)
@RequiredArgsConstructor
public class ProductionConfigController {
    private final ProductionConfigService service;

    @Operation(summary = "List production stages")
    @GetMapping("/catalog/production-stages")
    public ApiResponse<List<ProductionStageResponse>> stages() { return ApiResponse.ok(service.getStages()); }

    @Operation(summary = "Add a step to a production stage")
    @PostMapping("/production-stages/{id}/steps")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<ProductionStepResponse> add(@PathVariable Long id,
            @Valid @RequestBody SaveProductionStepRequest request) {
        return ApiResponse.ok(service.addStep(id, request));
    }

    @Operation(summary = "Update a production step")
    @PutMapping("/production-steps/{id}")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<ProductionStepResponse> update(@PathVariable Long id,
            @Valid @RequestBody SaveProductionStepRequest request) {
        return ApiResponse.ok(service.updateStep(id, request));
    }

    @Operation(summary = "Activate a production step")
    @PostMapping("/production-steps/{id}/activate")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<ProductionStepResponse> activate(@PathVariable Long id,
            @Valid @RequestBody VersionActionRequest request) {
        return ApiResponse.ok(service.setActive(id, true, request));
    }

    @Operation(summary = "Deactivate a production step")
    @PostMapping("/production-steps/{id}/deactivate")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<ProductionStepResponse> deactivate(@PathVariable Long id,
            @Valid @RequestBody VersionActionRequest request) {
        return ApiResponse.ok(service.setActive(id, false, request));
    }
}
