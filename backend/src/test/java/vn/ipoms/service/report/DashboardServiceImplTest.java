package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.NamedCount;
import vn.ipoms.repository.report.ReportRows.SourceLens;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.report.impl.DashboardServiceImpl;

class DashboardServiceImplTest {
    @Test
    void exportContainsOnlyTheSelectedSeriesAndItsSourceRows() throws Exception {
        var analytics = mock(AnalyticsRepository.class);
        var service = new DashboardServiceImpl(analytics, mock(SystemParameterRepository.class),
                new ExcelExporter(), mock(AuthEventRepository.class));
        var filter = new DashboardExportFilter();
        filter.setFrom(LocalDate.of(2026, 11, 1));
        filter.setTo(LocalDate.of(2026, 11, 30));
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));
        filter.setMetric("defectGroup");
        filter.setKey("G1");
        var query = new AnalyticsRepository.DashboardSourceQuery(filter.getFrom(), filter.getTo(), null,
                "overview", "defectGroup", "G1", "LENS_TYPE", "DESIGN", "INDEX");
        when(analytics.dashboardSourceCount(query)).thenReturn(1L);
        when(analytics.dashboardSources(query, 50_000, 0)).thenReturn(List.of(sourceLens("RX-1")));
        when(analytics.defectGroups(filter.getFrom(), filter.getTo(), null))
                .thenReturn(List.of(new NamedCount("G1", "Group 1", 6), new NamedCount("G2", "Group 2", 12)));
        when(analytics.defectGroups(filter.getCompareFrom(), filter.getCompareTo(), null))
                .thenReturn(List.of(new NamedCount("G1", "Group 1", 4)));
        var authorities = List.of(new SimpleGrantedAuthority("DASHBOARD_OVERVIEW_VIEW"));
        var principal = UserPrincipal.builder().id(1L).username("director").authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
        try (var report = new XSSFWorkbook(new ByteArrayInputStream(service.export("overview", filter)))) {
            var data = report.getSheet("Data");
            assertThat(data.getLastRowNum()).isOne();
            assertThat(data.getRow(1).getCell(0).getStringCellValue()).isEqualTo("G1");
            assertThat(data.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(6);
            assertThat(data.getRow(1).getCell(2).getNumericCellValue()).isEqualTo(4);
            assertThat(data.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(2);
            assertThat(data.getRow(1).getCell(4).getNumericCellValue()).isEqualTo(50);
            assertThat(report.getSheet("Details").getRow(1).getCell(1).getStringCellValue()).isEqualTo("RX-1");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void blanksAggregatesDuplicateIndexBaseAndFamilyRows() {
        var analytics = mock(AnalyticsRepository.class);
        var service = new DashboardServiceImpl(analytics, mock(SystemParameterRepository.class),
                new ExcelExporter(), mock(AuthEventRepository.class));
        var filter = new vn.ipoms.dto.request.report.DashboardFilter();
        filter.setFrom(LocalDate.of(2026, 11, 1));
        filter.setTo(LocalDate.of(2026, 11, 30));
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));

        when(analytics.blankRows(filter.getFrom(), filter.getTo(), null)).thenReturn(List.of(
                new BlankUsage("1.60 MR-8", "4.00", 70, null, "Essilor", "1.60 MR-8 / MR-8 / SV", 2, 0),
                new BlankUsage("1.60 MR-8", "4.00", 75, null, "Essilor", "1.60 MR-8 / MR-8 / SV", 2, 1)
        ));
        when(analytics.blankRows(filter.getCompareFrom(), filter.getCompareTo(), null)).thenReturn(List.of());
        when(analytics.revenue(filter.getCompareFrom(), filter.getCompareTo(), null)).thenReturn(java.math.BigDecimal.ZERO);

        var res = service.blanks(filter);
        assertThat(res.lossByFamily()).hasSize(1);
        assertThat(res.lossByFamily().get(0).family()).isEqualTo("1.60 MR-8 / MR-8 / SV");
        assertThat(res.lossByFamily().get(0).used()).isEqualTo(4L);
        assertThat(res.lossByFamily().get(0).remake()).isEqualTo(1L);

        assertThat(res.indexBase()).hasSize(1);
        assertThat(res.indexBase().get(0).count()).isEqualTo(4L);
    }

    private static SourceLens sourceLens(String orderCode) {
        return new SourceLens(1L, null, orderCode, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
