package vn.ipoms.controller.scope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.security.UserPrincipal;

/**
 * UC-DE-04: search, filter, sort and paging of GET /rx-orders, and the CS view of the same endpoint (UC-CS-09). The
 * data scope by role (V1-V6, V29) is in {@link OrderDataScopeTest}, the hidden wholesale total (V24) in
 * DealerAccountPriceViewTest. The three orders of the fixture are RECEIVED and dated 20/12/2026.
 */
class OrderListTest extends DataScopeFixture {

    private static final String AN = "70001-RX-0003";
    private static final String BINH = "70001-RX-0004";
    private static final String NOVEMBER = "70001-RX-0005";

    @Autowired private RecallRequestRepository recalls;
    @Autowired private CannotProduceReportRepository cannotProduceReports;
    @Autowired private ReasonCategoryRepository reasons;

    /** Dealer A: An at the last second of 21/12 (A1), Binh at the first of 22/12 (A2), one of 05/11 without branch. */
    @BeforeEach
    void createOrders() {
        order(AN, dealerA, branchA1, OrderStatusCode.PENDING, LocalDateTime.of(2026, 12, 21, 23, 59, 59), "Nguyễn An");
        order(BINH, dealerA, branchA2, OrderStatusCode.PENDING, LocalDateTime.of(2026, 12, 22, 0, 0), "Nguyễn Bình");
        order(NOVEMBER, dealerA, null, OrderStatusCode.PENDING, LocalDateTime.of(2026, 11, 5, 8, 0), "Trần Cường");
    }

    // ----- Data scope -----

    @Test
    @DisplayName("V7 [Abnormal]: Sales chọn đúng đại lý nhưng chi nhánh của đại lý ngoài phạm vi: 403")
    void branchOfAnUnassignedDealerIsRefused() throws Exception {
        expectError(403, "FORBIDDEN", salesWhoLeftA(),
                "dealerId", dealerB.getId().toString(), "branchId", branchA1.getId().toString());
    }

    @Test
    @DisplayName("V30 [Abnormal]: Sales lọc chi nhánh không tồn tại: 403")
    void unknownBranchIsRefused() throws Exception {
        expectError(403, "FORBIDDEN", salesOfA(), "branchId", "999999");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEALER", "BRANCH"})
    @DisplayName("V38 [Abnormal]: Tài khoản đại lý / chi nhánh chưa gắn đại lý: 403, không thấy đơn nào")
    void dealerAccountWithoutADealerIsRefused(String role) throws Exception {
        expectError(403, "FORBIDDEN", principal(headOfficeA.getId(), null, null, role));
    }

    @Test
    @DisplayName("V8 [Abnormal]: Từ khóa trùng đơn của đại lý khác: không trả về")
    void keywordStaysInsideTheScope() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "70002")).isEmpty();
        assertThat(codes(salesOfA(), "keyword", "70002")).isEmpty();
    }

    @Test
    @DisplayName("V28 [Abnormal]: Đơn đã xóa mềm không hiện trong danh sách")
    void deletedOrderIsNotListed() throws Exception {
        orderA1.setDeleted(true);
        orders.saveAndFlush(orderA1);

        assertThat(codes(headOfficeOfA(), "keyword", orderA1.getOrderCode())).isEmpty();
    }

    // ----- Default view, search and filters -----

    @Test
    @DisplayName("V9 [Normal]: Không có điều kiện: mọi đơn trong phạm vi, mới nhất trước, 20 dòng một trang")
    void defaultViewIsNewestFirst() throws Exception {
        DocumentContext page = list(branchA1Account());

        assertThat(page.<List<String>>read("$.data.content[*].orderCode")).containsExactly(AN, "70001-RX-0001");
        assertThat(page.<Integer>read("$.data.size")).isEqualTo(20);
    }

    @Test
    @DisplayName("V10 [Normal]: Sales mở đơn của một đại lý: có cả đơn các tháng trước")
    void dealerFilterHasNoDateLimit() throws Exception {
        assertThat(codes(salesOfA(), "dealerId", dealerA.getId().toString()))
                .containsExactlyInAnyOrder(BINH, AN, "70001-RX-0001", "70001-RX-0002", NOVEMBER);
    }

    @Test
    @DisplayName("V11, V12 [Normal]: Từ khóa khớp một phần mã đơn hoặc tên khách, không phân biệt hoa thường")
    void keywordMatchesCodeOrCustomer() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "rx-0003")).containsExactly(AN);
        assertThat(codes(headOfficeOfA(), "keyword", " NGUYỄN ")).containsExactly(BINH, AN);
    }

    @Test
    @DisplayName("V33 [Boundary]: Từ khóa toàn dấu cách như không nhập")
    void blankKeywordIsIgnored() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "   ")).hasSize(5);
    }

    @Test
    @DisplayName("V39 [Abnormal]: Ký tự %, _ và ! trong từ khóa được tìm đúng nghĩa")
    void wildcardsInTheKeywordArePlainCharacters() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "%")).isEmpty();
        assertThat(codes(headOfficeOfA(), "keyword", "0_01-RX")).isEmpty();

        order("70001-RX-0007", dealerA, branchA1, OrderStatusCode.PENDING, LocalDateTime.of(2026, 12, 23, 9, 0),
                "Giảm 10%!");
        assertThat(codes(headOfficeOfA(), "keyword", "10%!")).containsExactly("70001-RX-0007");
    }

    @Test
    @DisplayName("V13 [Normal]: Lọc theo một hoặc nhiều trạng thái")
    void statusFilter() throws Exception {
        assertThat(codes(headOfficeOfA(), "statusCodes", "PENDING")).containsExactly(BINH, AN, NOVEMBER);
        assertThat(codes(headOfficeOfA(), "statusCodes", "PENDING,RECEIVED")).hasSize(5);
        assertThat(codes(headOfficeOfA(), "statusCodes", "")).hasSize(5);
    }

    @Test
    @DisplayName("V14 [Boundary]: Từ ngày = đến ngày: lấy đến giây cuối của ngày, không lấy đầu ngày sau")
    void oneDayRangeCoversTheWholeDay() throws Exception {
        assertThat(codes(headOfficeOfA(), "fromDate", "2026-12-21", "toDate", "2026-12-21")).containsExactly(AN);
    }

    @Test
    @DisplayName("V31, V32 [Boundary]: Chỉ nhập từ ngày hoặc chỉ nhập đến ngày")
    void openDateRanges() throws Exception {
        assertThat(codes(headOfficeOfA(), "fromDate", "2026-12-21")).containsExactly(BINH, AN);
        assertThat(codes(headOfficeOfA(), "toDate", "2026-12-19")).containsExactly(NOVEMBER);
    }

    @Test
    @DisplayName("V15 [Normal]: Từ khóa, trạng thái và ngày phải cùng thỏa")
    void conditionsAreCombined() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "Nguyễn", "statusCodes", "PENDING",
                "fromDate", "2026-12-22", "toDate", "2026-12-31")).containsExactly(BINH);
    }

    @Test
    @DisplayName("V16, V17 [Normal]: Head Office và Sales lọc một chi nhánh trong phạm vi")
    void branchFilterInsideTheScope() throws Exception {
        String dealerId = dealerA.getId().toString();

        assertThat(codes(headOfficeOfA(), "dealerId", dealerId, "branchId", branchA2.getId().toString()))
                .containsExactly(BINH, "70001-RX-0002");
        assertThat(codes(salesOfA(), "dealerId", dealerId, "branchId", branchA1.getId().toString()))
                .containsExactly(AN, "70001-RX-0001");
    }

    @Test
    @DisplayName("V41 [Normal]: Branch gửi đúng chi nhánh của mình: hợp lệ")
    void branchMaySendItsOwnBranch() throws Exception {
        assertThat(codes(branchA1Account(), "branchId", branchA1.getId().toString()))
                .containsExactly(AN, "70001-RX-0001");
    }

    @Test
    @DisplayName("V42 [Normal]: Lọc đơn có hoặc không có yêu cầu thu hồi đang chờ")
    void recallPendingFilter() throws Exception {
        recall(orderA1);

        assertThat(codes(headOfficeOfA(), "recallPending", "true")).containsExactly("70001-RX-0001");
        assertThat(codes(headOfficeOfA(), "recallPending", "false")).hasSize(4).doesNotContain("70001-RX-0001");
    }

    // ----- Invalid conditions -----

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "V18 từ ngày sau đến ngày, 2026-12-22, 2026-12-21, , dateRangeValid",
            "V36 trạng thái không tồn tại, , , ABC, statusCodes",
            "V50 ngày không tồn tại, 2026-13-40, , , fromDate"
    })
    @DisplayName("V18, V36, V50 [Abnormal]: Điều kiện lọc không hợp lệ: 400, lỗi đúng trường")
    void invalidFilterIsRefused(String label, String from, String to, String status, String field) throws Exception {
        DocumentContext error = expectError(400, "VALIDATION_FAILED", headOfficeOfA(),
                "fromDate", from, "toDate", to, "statusCodes", status);

        assertThat(error.<List<String>>read("$.errors[*].field")).containsExactly(field);
    }

    @Test
    @DisplayName("V19, V20 [Boundary]: Từ khóa 100 ký tự hợp lệ, 101 ký tự bị từ chối")
    void keywordLength() throws Exception {
        assertThat(codes(headOfficeOfA(), "keyword", "a".repeat(100))).isEmpty();

        DocumentContext error = expectError(400, "VALIDATION_FAILED", headOfficeOfA(), "keyword", "a".repeat(101));
        assertThat(error.<List<String>>read("$.errors[*].field")).containsExactly("keyword");
        assertThat(error.<List<String>>read("$.errors[*].message"))
                .containsExactly("Exceeds the maximum length of 100 characters.");
    }

    @Test
    @DisplayName("V35 [Abnormal]: Sắp xếp theo cột không hỗ trợ: 400")
    void unknownSortColumnIsRefused() throws Exception {
        expectError(400, "BAD_REQUEST", headOfficeOfA(), "sort", "passwordHash,asc");
    }

    // ----- Paging, sorting and columns -----

    @Test
    @DisplayName("V21 [Boundary]: 21 đơn: trang đầu 20 dòng, trang sau 1 dòng, tổng 21")
    void twentyOneOrdersMakeTwoPages() throws Exception {
        for (int minute = 0; minute < 21; minute++) {
            order("70001-RX-1%03d".formatted(minute), dealerA, branchA1, OrderStatusCode.RECEIVED,
                    LocalDateTime.of(2026, 12, 25, 9, minute), "Khách phân trang");
        }

        DocumentContext first = list(headOfficeOfA(), "keyword", "phân trang");
        assertThat(first.<List<String>>read("$.data.content[*].orderCode")).hasSize(20).startsWith("70001-RX-1020");
        assertThat(first.<Integer>read("$.data.totalElements")).isEqualTo(21);
        assertThat(first.<Integer>read("$.data.totalPages")).isEqualTo(2);
        assertThat(codes(headOfficeOfA(), "keyword", "phân trang", "page", "1")).containsExactly("70001-RX-1000");
    }

    @Test
    @DisplayName("V37 [Boundary]: Xin 101 dòng một trang: chỉ nhận tối đa 100")
    void pageSizeIsCapped() throws Exception {
        assertThat(list(headOfficeOfA(), "size", "101").<Integer>read("$.data.size")).isEqualTo(100);
    }

    @Test
    @DisplayName("V22 [Normal]: Sắp xếp theo tên khách, vẫn giữ bộ lọc")
    void sortKeepsTheFilter() throws Exception {
        assertThat(codes(headOfficeOfA(), "statusCodes", "PENDING", "sort", "customerName,desc"))
                .containsExactly(NOVEMBER, BINH, AN);
    }

    @Test
    @DisplayName("V40 [Boundary]: Đơn cùng ngày giờ: xếp theo mã đơn giảm dần, không theo thứ tự lưu")
    void sameOrderDateFollowsTheOrderCode() throws Exception {
        LocalDateTime sameTime = LocalDateTime.of(2026, 12, 26, 10, 0);
        order("70001-RX-0009", dealerA, branchA1, OrderStatusCode.PENDING, sameTime, "Khách trước");
        order("70001-RX-0008", dealerA, branchA1, OrderStatusCode.PENDING, sameTime, "Khách sau");

        assertThat(codes(headOfficeOfA(), "fromDate", "2026-12-26")).containsExactly("70001-RX-0009", "70001-RX-0008");
        assertThat(codes(headOfficeOfA(), "fromDate", "2026-12-26", "sort", "orderCode,asc"))
                .containsExactly("70001-RX-0008", "70001-RX-0009");
    }

    @Test
    @DisplayName("V23 [Normal]: Không có đơn phù hợp: danh sách rỗng, không lỗi")
    void noMatchIsAnEmptyPage() throws Exception {
        DocumentContext page = list(headOfficeOfA(), "keyword", "không có đơn này");

        assertThat(page.<List<Object>>read("$.data.content")).isEmpty();
        assertThat(page.<Integer>read("$.data.totalElements")).isZero();
    }

    @Test
    @DisplayName("V25 [Normal]: Sales thấy giá lẻ, tổng sau chiết khấu và tên Sales của đơn")
    void salesSeesBothPrices() throws Exception {
        orderA1.setSalesEmployee(employees.findByUserId(salesS.getId()).orElseThrow());
        orders.saveAndFlush(orderA1);

        Map<String, Object> row = row(salesOfA(), "70001-RX-0001");

        assertThat(row).containsEntry("retailTotal", 1_000_000).containsEntry("total", 900_000)
                .containsEntry("salesName", "Sales NV701").containsEntry("branchName", "Chi nhanh 70001-CN01");
    }

    @Test
    @DisplayName("V34 [Normal]: Đơn không có chi nhánh và Sales: hai cột trống, không lỗi")
    void orderWithoutBranchOrSales() throws Exception {
        assertThat(row(headOfficeOfA(), NOVEMBER)).containsEntry("branchName", null).containsEntry("salesName", null);
    }

    // ----- CS view of the same endpoint (UC-CS-09) -----

    @Test
    @DisplayName("V43 [Normal], V44 [Abnormal]: CS thấy đơn đã gửi của mọi đại lý, trừ đơn đang bị giữ")
    void csSeesReleasedOrdersOfEveryDealer() throws Exception {
        orderA1.setHoldDiscount(true);
        orderA2.setHoldCredit(true);
        orders.saveAllAndFlush(List.of(orderA1, orderA2));

        assertThat(codes(cs())).containsExactlyInAnyOrder(BINH, AN, NOVEMBER, "70002-RX-0001");
    }

    @Test
    @DisplayName("V45 [Normal], V46 [Boundary]: CS tìm theo mã hoặc tên đại lý; ký tự % được tìm đúng nghĩa")
    void csKeywordMatchesTheDealer() throws Exception {
        assertThat(codes(cs(), "keyword", "70002")).containsExactly("70002-RX-0001");
        assertThat(codes(cs(), "keyword", "dai ly 70001")).hasSize(5);
        assertThat(codes(cs(), "keyword", "%")).isEmpty();
    }

    @Test
    @DisplayName("V47 [Normal]: CS không thấy giá; ngày cần hàng lấy ngày dự kiến, chưa có thì lấy ngày yêu cầu")
    void csRowHasDueDateAndNoPrice() throws Exception {
        orderA1.setRequestedDate(LocalDate.of(2026, 12, 28));
        orderA2.setRequestedDate(LocalDate.of(2026, 12, 28));
        orderA2.setExpectedDate(LocalDate.of(2026, 12, 30));
        orders.saveAllAndFlush(List.of(orderA1, orderA2));

        assertThat(row(cs(), "70001-RX-0001")).containsEntry("dueDate", "28/12/2026")
                .containsEntry("retailTotal", null).containsEntry("total", null).containsEntry("itemCount", 0);
        assertThat(row(cs(), "70001-RX-0002")).containsEntry("dueDate", "30/12/2026");
    }

    @Test
    @DisplayName("V48 [Normal]: CS thấy cờ thu hồi, cờ không sản xuất được và ngày phôi về")
    void csRowHasTheReviewFlags() throws Exception {
        recall(orderA1);
        cannotProduce(orderA1);
        RxOrder waiting = order("70001-RX-0006", dealerA, branchA1, OrderStatusCode.WAITING_BLANK,
                LocalDateTime.of(2026, 12, 23, 9, 0), "Khách chờ phôi");
        waiting.setExpectedBlankDate(LocalDate.of(2026, 12, 31));
        cannotProduce(orders.saveAndFlush(waiting));
        cannotProduce(orders.findOne((root, query, cb) -> cb.equal(root.get("orderCode"), AN)).orElseThrow());

        assertThat(row(cs(), "70001-RX-0001")).containsEntry("recallPending", true)
                .containsEntry("cannotProduceReported", true).containsEntry("expectedBlankDate", null);
        assertThat(row(cs(), "70001-RX-0006")).containsEntry("recallPending", false)
                .containsEntry("cannotProduceReported", true).containsEntry("expectedBlankDate", "31/12/2026");
        assertThat(row(cs(), "70001-RX-0002")).containsEntry("cannotProduceReported", false);
        // Still PENDING: the report no longer counts.
        assertThat(row(cs(), AN)).containsEntry("cannotProduceReported", false);
    }

    @Test
    @DisplayName("V49 [Normal]: CS không có đơn phù hợp: danh sách rỗng")
    void csEmptyPage() throws Exception {
        assertThat(codes(cs(), "keyword", "không có đơn này")).isEmpty();
    }

    // ----- helpers -----

    private UserPrincipal cs() {
        return principal(salesS.getId(), null, null, "CS");
    }

    private RxOrder order(String code, Dealer dealer, Branch branch, OrderStatusCode statusCode,
                          LocalDateTime submittedAt, String customer) {
        OrderStatus status = statuses.findByCode(statusCode.name()).orElseGet(() -> statuses.saveAndFlush(
                OrderStatus.builder().id(statusCode.getId()).code(statusCode.name()).name(statusCode.name()).build()));
        return orders.saveAndFlush(RxOrder.builder().orderCode(code).dealer(dealer).branch(branch)
                .createdBy(headOfficeA.getId()).orderSource(OrderSource.DEALER).orderStatus(status)
                .customerName(customer).submittedAt(submittedAt).retailTotal(new BigDecimal("1000000"))
                .totalAmount(new BigDecimal("900000")).build());
    }

    private void recall(RxOrder order) {
        recalls.saveAndFlush(RecallRequest.builder().rxOrder(order).reason("Khách đổi ý").requestedBy(headOfficeA)
                .build());
    }

    private void cannotProduce(RxOrder order) {
        ReasonCategory reason = reasons.saveAndFlush(ReasonCategory.builder().id(1L).name("Không có phôi").build());
        cannotProduceReports.saveAndFlush(CannotProduceReport.builder().rxOrder(order).reasonCategory(reason)
                .explanation("Không có phôi phù hợp với độ này").createdBy(salesS.getId()).build());
    }

    private List<String> codes(UserPrincipal principal, String... params) throws Exception {
        return list(principal, params).read("$.data.content[*].orderCode");
    }

    private Map<String, Object> row(UserPrincipal principal, String orderCode) throws Exception {
        List<Map<String, Object>> rows = list(principal, "size", "100")
                .read("$.data.content[?(@.orderCode == '" + orderCode + "')]");
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private DocumentContext list(UserPrincipal principal, String... params) throws Exception {
        MockHttpServletResponse response = call(principal, params);
        assertThat(response.getStatus()).isEqualTo(200);
        return JsonPath.parse(response.getContentAsString(StandardCharsets.UTF_8));
    }

    private DocumentContext expectError(int status, String code, UserPrincipal principal, String... params)
            throws Exception {
        MockHttpServletResponse response = call(principal, params);
        assertThat(response.getStatus()).isEqualTo(status);
        DocumentContext body = JsonPath.parse(response.getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.<String>read("$.code")).isEqualTo(code);
        return body;
    }

    /** Name / value pairs; a null value is not sent. */
    private MockHttpServletResponse call(UserPrincipal principal, String... params) throws Exception {
        var request = get("/api/v1/rx-orders").with(user(principal));
        for (int index = 0; index < params.length; index += 2) {
            if (params[index + 1] != null) {
                request.param(params[index], params[index + 1]);
            }
        }
        return mvc.perform(request).andReturn().getResponse();
    }
}
