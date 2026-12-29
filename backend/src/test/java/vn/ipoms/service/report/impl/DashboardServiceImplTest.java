package vn.ipoms.service.report.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.report.BlankReportRepository;
import vn.ipoms.repository.report.DashboardSourceRepository;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductReportRepository;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.NamedCount;
import vn.ipoms.repository.report.ReportRows.SourceLens;
import vn.ipoms.repository.report.RxTechnicalReportRepository;
import vn.ipoms.security.UserPrincipal;

/**
 * UC-DR dashboards: each screen is read by its own class; this service checks the screen permission, that the
 * figure belongs to the screen (GBR-DR-01) and hides money figures from the Lab Leader on export (GBR-LL-24).
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);
    private static final byte[] EXCEL = {1, 2, 3};

    @Mock
    private OverviewDashboard overviewDashboard;
    @Mock
    private ProductDashboard productDashboard;
    @Mock
    private BlankDashboard blankDashboard;
    @Mock
    private RxTechnicalDashboard rxTechnicalDashboard;
    @Mock
    private DashboardSourceList sourceList;
    @Mock
    private DashboardExcelExport excelExport;

    @InjectMocks
    private DashboardServiceImpl service;

    @AfterEach
    void clearUser() {
        SecurityContextHolder.clearContext();
    }

    private static void signIn(String... authorities) {
        var granted = Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList();
        var principal = UserPrincipal.builder().id(1L).username("user").authorities(granted).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, granted));
    }

    private static DashboardFilter november() {
        var filter = new DashboardFilter();
        filter.setFrom(LocalDate.of(2026, 11, 1));
        filter.setTo(LocalDate.of(2026, 11, 30));
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));
        return filter;
    }

    private static DashboardSourceFilter sourceFilter(String screen, String metric) {
        var filter = new DashboardSourceFilter();
        filter.setScreen(screen);
        filter.setMetric(metric);
        filter.setFrom(LocalDate.of(2026, 11, 1));
        filter.setTo(LocalDate.of(2026, 11, 30));
        return filter;
    }

    private static DashboardExportFilter exportFilter(String metric) {
        var filter = new DashboardExportFilter();
        filter.setFrom(LocalDate.of(2026, 11, 1));
        filter.setTo(LocalDate.of(2026, 11, 30));
        filter.setMetric(metric);
        return filter;
    }

    private static ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    @Test
    @DisplayName("UTC001 overview: returns the overview read for the period")
    void utc001Overview() {
        var filter = november();
        var result = mock(DashboardResponses.Overview.class);
        when(overviewDashboard.read(filter)).thenReturn(result);

        assertThat(service.overview(filter)).isSameAs(result);
    }

    @Test
    @DisplayName("UTC002 products: returns the product screen read for the period")
    void utc002Products() {
        var filter = november();
        var result = mock(DashboardResponses.Products.class);
        when(productDashboard.read(filter)).thenReturn(result);

        assertThat(service.products(filter)).isSameAs(result);
    }

    @Test
    @DisplayName("UTC003 blanks: returns the blank screen read for the period")
    void utc003Blanks() {
        var filter = november();
        var result = mock(DashboardResponses.Blanks.class);
        when(blankDashboard.read(filter)).thenReturn(result);

        assertThat(service.blanks(filter)).isSameAs(result);
    }

    @Test
    @DisplayName("UTC004 blanks: rows of the same index, base and family are added up")
    void utc004BlanksAggregatesDuplicateIndexBaseAndFamilyRows() {
        var overview = mock(OverviewReportRepository.class);
        var blanks = mock(BlankReportRepository.class);
        var realService = realService(overview, blanks, mock(DashboardSourceRepository.class));
        var filter = november();
        when(blanks.blankRows(filter.getFrom(), filter.getTo(), null)).thenReturn(List.of(
                new BlankUsage("1.60 MR-8", "4.00", 70, null, "Essilor", "1.60 MR-8 / MR-8 / SV", 2, 0),
                new BlankUsage("1.60 MR-8", "4.00", 75, null, "Essilor", "1.60 MR-8 / MR-8 / SV", 2, 1)));
        when(blanks.blankRows(filter.getCompareFrom(), filter.getCompareTo(), null)).thenReturn(List.of());
        when(overview.revenue(filter.getCompareFrom(), filter.getCompareTo(), null))
                .thenReturn(java.math.BigDecimal.ZERO);

        var res = realService.blanks(filter);

        assertThat(res.lossByFamily()).hasSize(1);
        assertThat(res.lossByFamily().get(0).family()).isEqualTo("1.60 MR-8 / MR-8 / SV");
        assertThat(res.lossByFamily().get(0).used()).isEqualTo(4L);
        assertThat(res.lossByFamily().get(0).remake()).isEqualTo(1L);
        assertThat(res.indexBase()).hasSize(1);
        assertThat(res.indexBase().get(0).count()).isEqualTo(4L);
    }

    @Test
    @DisplayName("UTC005 rxTechnical: returns the RX technical screen read for the period")
    void utc005RxTechnical() {
        var filter = november();
        var result = mock(DashboardResponses.RxTechnical.class);
        when(rxTechnicalDashboard.read(filter)).thenReturn(result);

        assertThat(service.rxTechnical(filter)).isSameAs(result);
    }

    @Test
    @DisplayName("UTC006 sources: a user allowed to open the screen gets the source rows of the figure")
    void utc006SourcesPermitted() {
        signIn("DASHBOARD_OVERVIEW_VIEW");
        var filter = sourceFilter("overview", "defectGroup");
        var page = new PageResponse<DashboardResponses.SourceRow>(List.of(), 0, 20, 0, 0, true);
        when(sourceList.read(DashboardMetric.DEFECT_GROUP, filter, PAGE)).thenReturn(page);

        assertThat(service.sources(filter, PAGE)).isSameAs(page);
    }

    @Test
    @DisplayName("UTC007 sources: the screen name is read without regard to case")
    void utc007SourcesScreenCaseInsensitive() {
        signIn("DASHBOARD_RX_VIEW");
        var filter = sourceFilter("RX-Technical", "orders");

        service.sources(filter, PAGE);

        verify(sourceList).read(DashboardMetric.ORDERS, filter, PAGE);
    }

    @ParameterizedTest(name = "screen {0}, figure {1} -> {2}")
    @CsvSource({
        "sales, revenue, BAD_REQUEST",
        "overview, blanks, BAD_REQUEST",
        "overview, Revenue, BAD_REQUEST",
        "blanks, blanks, FORBIDDEN"
    })
    @DisplayName("UTC008 sources: an unknown screen, a figure of another screen or a screen without permission "
            + "is refused")
    void utc008SourcesRefused(String screen, String metric, ErrorCode expected) {
        signIn("DASHBOARD_OVERVIEW_VIEW");

        assertThat(errorOf(() -> service.sources(sourceFilter(screen, metric), PAGE))).isEqualTo(expected);
        verify(sourceList, never()).read(any(), any(), any());
    }

    @Test
    @DisplayName("UTC009 sources: a request without a signed-in user is refused")
    void utc009SourcesWithoutUser() {
        assertThat(errorOf(() -> service.sources(sourceFilter("overview", "lenses"), PAGE)))
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC010 export: the Director exports a money figure")
    void utc010ExportCommercialByDirector() {
        signIn("DASHBOARD_OVERVIEW_VIEW", "ROLE_DIRECTOR");
        var filter = exportFilter("revenue");
        when(excelExport.export(DashboardMetric.REVENUE, filter)).thenReturn(EXCEL);

        assertThat(service.export("overview", filter)).isSameAs(EXCEL);
    }

    @Test
    @DisplayName("UTC011 export: the Lab Leader exports a quality figure")
    void utc011ExportQualityByLabLeader() {
        signIn("DASHBOARD_OVERVIEW_VIEW", "ROLE_LAB_LEADER");
        var filter = exportFilter("defects");
        when(excelExport.export(DashboardMetric.DEFECTS, filter)).thenReturn(EXCEL);

        assertThat(service.export("overview", filter)).isSameAs(EXCEL);
    }

    @Test
    @DisplayName("UTC012 export: the Lab Leader may not export a money figure")
    void utc012ExportCommercialByLabLeader() {
        signIn("DASHBOARD_OVERVIEW_VIEW", "ROLE_LAB_LEADER");

        assertThat(errorOf(() -> service.export("overview", exportFilter("revenue"))))
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(excelExport, never()).export(any(), any());
    }

    @Test
    @DisplayName("UTC013 export: a user who is both Lab Leader and Director exports a money figure")
    void utc013ExportCommercialByLabLeaderAndDirector() {
        signIn("DASHBOARD_OVERVIEW_VIEW", "ROLE_LAB_LEADER", "ROLE_DIRECTOR");
        var filter = exportFilter("design");
        when(excelExport.export(DashboardMetric.DESIGN, filter)).thenReturn(EXCEL);

        assertThat(service.export("overview", filter)).isSameAs(EXCEL);
    }

    @ParameterizedTest(name = "screen {0}, figure {1} -> {2}")
    @CsvSource({
        "sales, revenue, BAD_REQUEST",
        "rx-technical, revenue, BAD_REQUEST",
        "blanks, blanks, FORBIDDEN"
    })
    @DisplayName("UTC014 export: an unknown screen, a figure of another screen or a screen without permission "
            + "is refused")
    void utc014ExportRefused(String screen, String metric, ErrorCode expected) {
        signIn("DASHBOARD_OVERVIEW_VIEW", "DASHBOARD_RX_VIEW", "ROLE_DIRECTOR");

        assertThat(errorOf(() -> service.export(screen, exportFilter(metric)))).isEqualTo(expected);
        verify(excelExport, never()).export(any(), any());
    }

    @Test
    @DisplayName("UTC015 export: the file holds only the chosen series and its source rows")
    void utc015ExportContainsOnlyTheSelectedSeriesAndItsSourceRows() throws Exception {
        var overview = mock(OverviewReportRepository.class);
        var sources = mock(DashboardSourceRepository.class);
        var realService = realService(overview, mock(BlankReportRepository.class), sources);
        var filter = exportFilter("defectGroup");
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));
        filter.setKey("G1");
        var query = new DashboardSourceRepository.DashboardSourceQuery(filter.getFrom(), filter.getTo(), null,
                DashboardMetric.DEFECT_GROUP, "G1", "LENS_TYPE", "DESIGN", "INDEX");
        when(sources.dashboardSourceCount(query)).thenReturn(1L);
        when(sources.dashboardSources(query, 50_000, 0)).thenReturn(List.of(sourceLens("RX-1")));
        when(overview.defectGroups(filter.getFrom(), filter.getTo(), null))
                .thenReturn(List.of(new NamedCount("G1", "Group 1", 6), new NamedCount("G2", "Group 2", 12)));
        when(overview.defectGroups(filter.getCompareFrom(), filter.getCompareTo(), null))
                .thenReturn(List.of(new NamedCount("G1", "Group 1", 4)));
        signIn("DASHBOARD_OVERVIEW_VIEW");

        try (var report = new XSSFWorkbook(new ByteArrayInputStream(realService.export("overview", filter)))) {
            var data = report.getSheet("Data");
            assertThat(data.getLastRowNum()).isOne();
            assertThat(data.getRow(1).getCell(0).getStringCellValue()).isEqualTo("G1");
            assertThat(data.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(6);
            assertThat(data.getRow(1).getCell(2).getNumericCellValue()).isEqualTo(4);
            assertThat(data.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(2);
            assertThat(data.getRow(1).getCell(4).getNumericCellValue()).isEqualTo(50);
            assertThat(report.getSheet("Details").getRow(1).getCell(1).getStringCellValue()).isEqualTo("RX-1");
        }
    }

    /** The real service and export over mocked repositories. */
    private static DashboardServiceImpl realService(OverviewReportRepository overview, BlankReportRepository blanks,
            DashboardSourceRepository sources) {
        var products = mock(ProductReportRepository.class);
        var rx = mock(RxTechnicalReportRepository.class);
        var thresholds = new DashboardThresholds(mock(SystemParameterRepository.class));
        var metaReader = new DashboardMetaReader(overview, thresholds);
        return new DashboardServiceImpl(new OverviewDashboard(overview, metaReader),
                new ProductDashboard(products, metaReader), new BlankDashboard(blanks, metaReader),
                new RxTechnicalDashboard(rx, metaReader), new DashboardSourceList(sources),
                new DashboardExcelExport(overview, products, blanks, rx, sources, thresholds, new ExcelExporter(),
                        mock(AuthEventRepository.class)));
    }

    private static SourceLens sourceLens(String orderCode) {
        return new SourceLens(1L, null, orderCode, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
