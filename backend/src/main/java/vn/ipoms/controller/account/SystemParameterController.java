package vn.ipoms.controller.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.account.UpdateSystemParameterRequest;
import vn.ipoms.dto.response.account.SystemParameterResponse;
import vn.ipoms.service.account.SystemParameterService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/system-parameters")
@RequiredArgsConstructor
public class SystemParameterController {

    private final SystemParameterService systemParameterService;

    @GetMapping
    public ApiResponse<List<SystemParameterResponse>> getAllParameters() {
        return ApiResponse.ok(systemParameterService.getParameters());
    }

    @GetMapping("/{key}")
    public ApiResponse<SystemParameterResponse> getParameter(@PathVariable String key) {
        return ApiResponse.ok(systemParameterService.getParameter(key));
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasAuthority('SYSTEM_PARAMETER_MANAGE')")
    public ApiResponse<SystemParameterResponse> updateParameter(
            @PathVariable String key,
            @Valid @RequestBody UpdateSystemParameterRequest request) {
        return ApiResponse.ok(systemParameterService.updateParameter(key, request));
    }
}
