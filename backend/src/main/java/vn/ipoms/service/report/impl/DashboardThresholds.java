package vn.ipoms.service.report.impl;

import java.math.BigDecimal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.repository.common.SystemParameterRepository;

/** The system parameters of the dashboards (GBR-DR-04). */
@Component
@RequiredArgsConstructor
class DashboardThresholds {

    private final SystemParameterRepository parameterRepository;

    DashboardResponses.Thresholds read() {
        return new DashboardResponses.Thresholds(param("DEFECT_RATE_TARGET_PERCENT", 5),
                param("DASHBOARD_ALERT_PERCENT", 10),
                param("DASHBOARD_ALERT_MIN_LENSES", 15).intValue(), param("DASHBOARD_MIN_SAMPLE", 10).intValue());
    }

    /** A system parameter, or its seeded default when it is missing or not a number. */
    private BigDecimal param(String key, int fallback) {
        return parameterRepository.findByParamKey(key).map(parameter -> {
            try {
                return new BigDecimal(parameter.getParamValue());
            } catch (NumberFormatException | NullPointerException e) {
                return BigDecimal.valueOf(fallback);
            }
        }).orElse(BigDecimal.valueOf(fallback));
    }
}
