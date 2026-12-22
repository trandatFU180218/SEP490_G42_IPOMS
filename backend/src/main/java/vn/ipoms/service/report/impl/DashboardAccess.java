package vn.ipoms.service.report.impl;

import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;

/** What the current user may see on the dashboards (GBR-DR-01). */
final class DashboardAccess {

    private DashboardAccess() {
    }

    /** The figure named in the request, when the screen exists, the user may open it and it has that figure. */
    static DashboardMetric permittedMetric(String screenCode, String metricCode) {
        var screen = DashboardMetric.Screen.of(screenCode).orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
        if (!SecurityUtils.hasAuthority(screen.getPermission())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return DashboardMetric.of(screen, metricCode).orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
    }

    /** GBR-LL-24: the Lab Leader sees the quality figures without revenue and prices. */
    static boolean hidesCommercialData() {
        return SecurityUtils.hasRole("LAB_LEADER") && !SecurityUtils.hasRole("DIRECTOR");
    }
}
