package vn.ipoms.service.report.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.repository.report.ReportRows.RxEye;
import vn.ipoms.repository.report.RxTechnicalReportRepository;

/** The RX Technical screen (UC-DR-04, GBR-DR-07): power and CYL count eyes, everything else counts orders. */
@Component
@RequiredArgsConstructor
class RxTechnicalDashboard {

    private static final List<String> POWER_RANGES = List.of("MYOPIA_LIGHT", "MYOPIA_MODERATE", "MYOPIA_HIGH",
            "MYOPIA_VERY_HIGH", "HYPEROPIA", "HYPEROPIA_HIGH");

    private final RxTechnicalReportRepository rxRepository;
    private final DashboardMetaReader metaReader;

    DashboardResponses.RxTechnical read(DashboardFilter filter) {
        String group = filter.getLensGroup();
        var eyes = new RxPeriods(rxRepository.rxRows(filter.getFrom(), filter.getTo(), group),
                rxRepository.rxRows(filter.getCompareFrom(), filter.getCompareTo(), group));
        Map<String, List<RxEye>> eyesByIndex = eyes.current().stream().collect(Collectors.groupingBy(RxEye::index));

        return new DashboardResponses.RxTechnical(metaReader.read(filter),
                eyes.orders(eye -> true),
                DashboardFigures.compared(eyes.current().size(), eyes.previous().size()),
                powerByIndex(eyesByIndex),
                highCylByIndex(eyesByIndex),
                overSpec(eyes),
                new DashboardResponses.SmartThin(eyes.orders(RxEye::smartThin), eyes.orders(RxEye::smartThinOver)),
                prism(eyes),
                tint(eyes),
                specialCoatings(eyes));
    }

    /** The eyes of the period and of the comparison period. */
    private record RxPeriods(List<RxEye> current, List<RxEye> previous) {

        /** Orders with an eye that meets the condition, in both periods. */
        Compared orders(Predicate<RxEye> condition) {
            return DashboardFigures.compared(DashboardRules.orderCount(current, condition),
                    DashboardRules.orderCount(previous, condition));
        }
    }

    private static List<DashboardResponses.PowerByIndex> powerByIndex(Map<String, List<RxEye>> eyesByIndex) {
        return eyesByIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.PowerByIndex(entry.getKey(), entry.getValue().size(),
                        eyesByPower(entry.getValue())))
                .toList();
    }

    private static List<DashboardResponses.HighCyl> highCylByIndex(Map<String, List<RxEye>> eyesByIndex) {
        return eyesByIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.HighCyl(entry.getKey(), entry.getValue().size(),
                        eyesBeyondCyl(entry.getValue(), 2),
                        eyesBeyondCyl(entry.getValue(), 3),
                        eyesBeyondCyl(entry.getValue(), 4)))
                .toList();
    }

    private static DashboardResponses.ComparedPair overSpec(RxPeriods eyes) {
        return new DashboardResponses.ComparedPair(eyes.orders(RxEye::overLimit),
                eyes.orders(eye -> eye.overLimit() && eye.overSpecCharged()));
    }

    private static DashboardResponses.Prism prism(RxPeriods eyes) {
        return new DashboardResponses.Prism(eyes.orders(DashboardRules::hasPrism),
                DashboardRules.ordersBy(eyes.current(), DashboardRules::prismRange),
                DashboardRules.prismBases(eyes.current()));
    }

    private static DashboardResponses.Tint tint(RxPeriods eyes) {
        return new DashboardResponses.Tint(eyes.orders(DashboardRules::hasTint),
                DashboardRules.ordersBy(eyes.current(), RxEye::tintType),
                DashboardRules.ordersBy(eyes.current(), DashboardRules::tintDensityLabel));
    }

    private static List<DashboardResponses.SpecialCoating> specialCoatings(RxPeriods eyes) {
        return List.of(
                new DashboardResponses.SpecialCoating("MIRROR", "Mirror coating", eyes.orders(RxEye::mirrorCoating)),
                new DashboardResponses.SpecialCoating("BLUE_RELAX_PHOTOCHROMIC", "Blue Relax on photochromic",
                        eyes.orders(RxEye::blueRelaxPhotochromic)),
                new DashboardResponses.SpecialCoating("POLARIZED", "Polarised", eyes.orders(RxEye::polarised)));
    }

    private static Map<String, Long> eyesByPower(List<RxEye> eyes) {
        Map<String, Long> ranges = new LinkedHashMap<>();
        for (String range : POWER_RANGES) {
            ranges.put(range, 0L);
        }

        for (RxEye eye : eyes) {
            ranges.merge(DashboardRules.powerRange(eye.sph()), 1L, Long::sum);
        }

        return ranges;
    }

    private static long eyesBeyondCyl(List<RxEye> eyes, int limit) {
        return eyes.stream().filter(eye -> DashboardRules.beyondCyl(eye, limit)).count();
    }
}
