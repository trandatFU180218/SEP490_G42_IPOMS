package vn.ipoms.controller.quality;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.quality.RenameDefectGroupRequest;
import vn.ipoms.dto.request.quality.SaveDefectCodeRequest;
import vn.ipoms.dto.response.quality.DefectCodeResponse;
import vn.ipoms.dto.response.quality.DefectGroupResponse;
import vn.ipoms.service.quality.DefectCatalogService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Defect Catalog", description = "Management of defect groups and defect codes")
@RestController
@RequestMapping(AppConstants.API_V1 + "/catalog")
@RequiredArgsConstructor
public class DefectCatalogController {
    private final DefectCatalogService service;

    @Operation(summary = "List defect groups")
    @GetMapping("/defect-groups")
    public ApiResponse<List<DefectGroupResponse>> groups() { return ApiResponse.ok(service.getGroups()); }

    @Operation(summary = "Rename a defect group")
    @PutMapping("/defect-groups/{id}")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<DefectGroupResponse> rename(@PathVariable Long id,
            @Valid @RequestBody RenameDefectGroupRequest request) {
        return ApiResponse.ok(service.renameGroup(id, request));
    }

    @Operation(summary = "List defect codes",
            description = "Optionally filtered by `groupId`. Inactive codes are excluded unless `includeInactive=true`.")
    @GetMapping("/defect-codes")
    public ApiResponse<List<DefectCodeResponse>> codes(@RequestParam(required = false) Long groupId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.ok(service.getCodes(groupId, includeInactive));
    }

    @Operation(summary = "Create a defect code")
    @PostMapping("/defect-codes")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<DefectCodeResponse> create(@Valid @RequestBody SaveDefectCodeRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @Operation(summary = "Update a defect code")
    @PutMapping("/defect-codes/{id}")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<DefectCodeResponse> update(@PathVariable Long id,
            @Valid @RequestBody SaveDefectCodeRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @Operation(summary = "Activate a defect code")
    @PostMapping("/defect-codes/{id}/activate")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<DefectCodeResponse> activate(@PathVariable Long id,
            @Valid @RequestBody VersionActionRequest request) {
        return ApiResponse.ok(service.setActive(id, true, request));
    }

    @Operation(summary = "Deactivate a defect code")
    @PostMapping("/defect-codes/{id}/deactivate")
    @PreAuthorize("hasAuthority('PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<DefectCodeResponse> deactivate(@PathVariable Long id,
            @Valid @RequestBody VersionActionRequest request) {
        return ApiResponse.ok(service.setActive(id, false, request));
    }
}
