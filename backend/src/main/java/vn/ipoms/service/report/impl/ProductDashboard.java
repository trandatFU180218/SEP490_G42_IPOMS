package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.repository.report.ProductReportRepository;
import vn.ipoms.repository.report.ReportRows.ProductFigures;

/** The Products screen: one row per value of an attribute, and the heat map (UC-DR-02, GBR-DR-05). */
@Component
@RequiredArgsConstructor
class ProductDashboard {

    private final ProductReportRepository productRepository;
    private final DashboardMetaReader metaReader;

    DashboardResponses.Products read(DashboardFilter filter) {
        String attribute = DashboardRules.normalizedAttribute(filter.getAttribute());

        return new DashboardResponses.Products(metaReader.read(filter), attribute, productRows(filter, attribute),
                heat(filter));
    }

    private List<DashboardResponses.ProductRow> productRows(DashboardFilter filter, String attribute) {
        String group = filter.getLensGroup();
        boolean hideCommercial = DashboardAccess.hidesCommercialData();
        Map<String, BigDecimal> soldBefore = productRepository
                .productRows(filter.getCompareFrom(), filter.getCompareTo(), attribute, group).stream()
                .collect(Collectors.toMap(ProductFigures::value, ProductFigures::sold, (first, second) -> first));

        return productRepository.productRows(filter.getFrom(), filter.getTo(), attribute, group).stream()
                .map(row -> new DashboardResponses.ProductRow(row.value(),
                        new Compared(row.sold(), soldBefore.getOrDefault(row.value(), BigDecimal.ZERO)),
                        hideCommercial ? null : row.revenue(), row.pairs(), row.lenses(), row.defects(),
                        row.warrantyCases()))
                .toList();
    }

    private DashboardResponses.Heat heat(DashboardFilter filter) {
        String x = DashboardRules.normalizedAttribute(filter.getHeatX());
        String y = DashboardRules.normalizedAttribute(filter.getHeatY());
        var cells = productRepository.heatRows(filter.getFrom(), filter.getTo(), x, y, filter.getLensGroup()).stream()
                .map(row -> new DashboardResponses.HeatCell(row.x(), row.y(), row.lenses(), row.defects()))
                .toList();
        List<String> xValues = cells.stream().map(DashboardResponses.HeatCell::x).distinct().toList();
        List<String> yValues = cells.stream().map(DashboardResponses.HeatCell::y).distinct().toList();

        return new DashboardResponses.Heat(x, y, xValues, yValues, cells);
    }
}
