package vn.ipoms.controller.common;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.common.SystemParameterResponse;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.util.AppConstants;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(AppConstants.API_V1 + "/system-parameters")
@RequiredArgsConstructor
public class SystemParameterController {

    private final SystemParameterRepository systemParameterRepository;

    @GetMapping
    public ApiResponse<List<SystemParameterResponse>> getAllParameters() {
        List<SystemParameter> list = systemParameterRepository.findAllByOrderByParamKeyAsc();
        List<SystemParameterResponse> resp = list.stream()
                .map(SystemParameterResponse::from)
                .toList();
        return ApiResponse.ok(resp);
    }

    @GetMapping("/{key}")
    public ApiResponse<SystemParameterResponse> getParameter(@PathVariable String key) {
        return systemParameterRepository.findByParamKey(key)
                .map(SystemParameterResponse::from)
                .map(ApiResponse::ok)
                .orElseGet(() -> {
                    // Default fallback if parameter is not seeded yet
                    String defaultValue = switch (key) {
                        case "DIA_MAX" -> "75";
                        case "STATION_IDLE_MINUTES", "IDLE" -> "5";
                        case "MAX_DISCOUNT_PERCENT" -> "65";
                        case "CREDIT_WARNING_PERCENT" -> "80";
                        case "DUE_SOON_DAYS" -> "1";
                        case "DEFAULT_PAYMENT_TERM_DAYS" -> "30";
                        default -> "0";
                    };
                    return ApiResponse.ok(SystemParameterResponse.builder()
                            .key(key)
                            .value(defaultValue)
                            .build());
                });
    }

    @PutMapping("/{key}")
    public ApiResponse<SystemParameterResponse> updateParameter(
            @PathVariable String key,
            @RequestBody Map<String, Object> body) {
        SystemParameter param = systemParameterRepository.findByParamKey(key)
                .orElseGet(() -> SystemParameter.builder()
                        .paramKey(key)
                        .paramValue(String.valueOf(body.get("value")))
                        .build());
        if (body.containsKey("value")) {
            param.setParamValue(String.valueOf(body.get("value")));
        }
        param = systemParameterRepository.save(param);
        return ApiResponse.ok(SystemParameterResponse.from(param));
    }
}
