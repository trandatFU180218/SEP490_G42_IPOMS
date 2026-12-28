package vn.ipoms.controller.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.EntityManager;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.RxOrderService;

/** UC-DE-03 Recall Order: POST /rx-orders/{id}/recall-requests. */
class RecallRequestTest extends RoleDataFixture {

    private static final String REASON = "Wrong AXIS of the right eye";
    private static final String FORBIDDEN_MESSAGE = "You do not have permission to perform this action.";
    private static final String CS_EMAIL = "cs801@t.vn";

    @Autowired private EntityManager em;
    @Autowired private ObjectMapper json;
    @Autowired private RxOrderService orderService;
    @Autowired private OrderOperationService operationService;
    @SpyBean private RecallRequestRepository recallStore;
    @MockBean private EmailService emailService;

    private User csUser;

    /** The order of the fixture is Received; its recall is removed, so that every case starts without one. */
    @BeforeEach
    void startWithoutARecall() {
        recalls.deleteAll();
        csUser = users.saveAndFlush(User.builder().username("t-cs-803").passwordHash("x").email(CS_EMAIL)
                .status(UserAccountStatus.ACTIVE).build());
        Role role = em.createQuery("select r from Role r where r.code = 'CS'", Role.class).getResultStream()
                .findFirst().orElseGet(() -> {
                    Role created = Role.builder().code("CS").name("CS").build();
                    em.persist(created);
                    return created;
                });
        em.persist(UserRole.builder().id(new UserRoleId(csUser.getId(), role.getId())).user(csUser).role(role)
                .build());
        reload();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    // ----- Success -----

    @Test
    @DisplayName("Branch thu hồi đơn của mình: lưu PENDING với lý do, người gửi, thời điểm; đơn không đổi")
    void branchRecallsItsOwnOrder() throws Exception {
        recall(branchAccount(), REASON).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.reason").value(REASON))
                .andExpect(jsonPath("$.data.requestedByName").value("t-br-801"))
                .andExpect(absent("$.data.decidedByName"))
                .andExpect(absent("$.data.decidedAt"));

        RecallRequest saved = onlyRecall();
        assertThat(saved.getRxOrder().getId()).isEqualTo(order.getId());
        assertThat(saved.getStatus()).isEqualTo(RecallRequestStatus.PENDING);
        assertThat(saved.getReason()).isEqualTo(REASON);
        assertThat(saved.getRequestedBy().getId()).isEqualTo(branchUser.getId());
        assertThat(saved.getRequestedAt()).isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.MINUTES));
        RxOrder unchanged = orders.findById(order.getId()).orElseThrow();
        assertThat(unchanged.getOrderStatus().getCode()).isEqualTo("RECEIVED");
        assertThat(unchanged.getVersion()).isEqualTo(order.getVersion());
        assertThat(unchanged.getTotalAmount()).isEqualByComparingTo("880000");
    }

    @ParameterizedTest(name = "branch order: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("Head Office thu hồi đơn của chi nhánh và đơn do chính trụ sở đặt (không có chi nhánh)")
    void headOfficeRecallsAnOrderOfItsDealer(boolean branchOrder) throws Exception {
        if (!branchOrder) {
            order.setBranch(null);
            saveOrder();
        }

        recall(headOffice(), REASON).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.requestedByName").value("t-ho-801"));

        assertThat(onlyRecall().getRequestedBy().getId()).isEqualTo(headOfficeUser.getId());
    }

    @Test
    @DisplayName("Sales thu hồi đơn của đại lý được giao: người gửi hiện tên nhân viên")
    void salesRecallsAnOrderOfAnAssignedDealer() throws Exception {
        recall(sales(), REASON).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.requestedByName").value("Sales 801"));

        assertThat(onlyRecall().getRequestedBy().getId()).isEqualTo(salesUser.getId());
    }

    @ParameterizedTest(name = "holdCredit={0}, holdDiscount={1}")
    @CsvSource({"true,false", "false,true"})
    @DisplayName("Đơn đang On Hold (công nợ / chiết khấu): vẫn thu hồi được, cờ giữ đơn không đổi")
    void heldOrderCanBeRecalled(boolean credit, boolean discount) throws Exception {
        order.setHoldCredit(credit);
        order.setHoldDiscount(discount);
        moveTo(OrderStatusCode.PENDING);

        recall(branchAccount(), REASON).andExpect(status().isCreated());

        assertThat(onlyRecall().getStatus()).isEqualTo(RecallRequestStatus.PENDING);
        RxOrder unchanged = orders.findById(order.getId()).orElseThrow();
        assertThat(unchanged.isHoldCredit()).isEqualTo(credit);
        assertThat(unchanged.isHoldDiscount()).isEqualTo(discount);
    }

    @ParameterizedTest(name = "previous request {0}")
    @EnumSource(value = RecallRequestStatus.class, names = {"DECLINED", "APPROVED"})
    @DisplayName("Yêu cầu trước đã được xử lý: gửi lại được, yêu cầu cũ giữ nguyên")
    void decidedRequestDoesNotBlockANewOne(RecallRequestStatus previous) throws Exception {
        savedRecall(previous);

        recall(branchAccount(), REASON).andExpect(status().isCreated());

        assertThat(recalls.findAll()).extracting(RecallRequest::getStatus)
                .containsExactlyInAnyOrder(previous, RecallRequestStatus.PENDING);
    }

    @Test
    @DisplayName("Sau khi gửi: chi tiết đơn có yêu cầu đang chờ (nhãn Recall requested)")
    void sentRequestIsShownOnTheOrder() throws Exception {
        recall(branchAccount(), REASON).andExpect(status().isCreated());
        reload();

        mvc.perform(get("/api/v1/rx-orders/" + order.getId()).with(user(branchAccount())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recallRequests[*].status", contains("PENDING")))
                .andExpect(jsonPath("$.data.recallRequests[*].reason", contains(REASON)));
    }

    // ----- Notification to CS/Lab -----

    @Test
    @DisplayName("Lưu xong mới báo CS/Lab qua email, có mã đơn và lý do")
    void customerServiceIsNotifiedAfterTheSave() throws Exception {
        recall(branchAccount(), REASON).andExpect(status().isCreated());
        verifyNoInteractions(emailService);

        commit();

        verify(emailService).send(eq(CS_EMAIL), ArgumentMatchers.contains("80001-RX-0001"),
                ArgumentMatchers.contains(REASON), eq(false));
    }

    @Test
    @DisplayName("Gửi email lỗi: yêu cầu thu hồi vẫn được lưu, không báo lỗi")
    void mailFailureDoesNotLoseTheRequest() throws Exception {
        doThrow(new IllegalStateException("mail queue full"))
                .when(emailService).send(anyString(), anyString(), anyString(), anyBoolean());

        recall(branchAccount(), REASON).andExpect(status().isCreated());
        commit();

        verify(emailService).send(eq(CS_EMAIL), anyString(), anyString(), anyBoolean());
        assertThat(onlyRecall().getStatus()).isEqualTo(RecallRequestStatus.PENDING);
    }

    @Test
    @DisplayName("Tài khoản CS không có email: không gửi, yêu cầu vẫn được lưu")
    void customerServiceWithoutEmailIsSkipped() throws Exception {
        em.find(User.class, csUser.getId()).setEmail(" ");
        reload();

        recall(branchAccount(), REASON).andExpect(status().isCreated());
        commit();

        verify(emailService, never()).send(eq(" "), any(), any(), anyBoolean());
        assertThat(onlyRecall().getStatus()).isEqualTo(RecallRequestStatus.PENDING);
    }

    // ----- Order status -----

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = OrderStatusCode.class,
            names = {"PENDING", "RECEIVED", "WAITING_BLANK", "READY_FOR_PRODUCTION"})
    @DisplayName("Đơn đã gửi, chưa sản xuất: thu hồi được, trạng thái đơn không đổi")
    void orderBeforeProductionCanBeRecalled(OrderStatusCode code) throws Exception {
        moveTo(code);

        recall(branchAccount(), REASON).andExpect(status().isCreated());

        assertThat(onlyRecall().getStatus()).isEqualTo(RecallRequestStatus.PENDING);
        assertThat(orders.findById(order.getId()).orElseThrow().getOrderStatus().getCode()).isEqualTo(code.name());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = OrderStatusCode.class, names = {"IN_PROCESS", "READY_TO_DELIVERY", "ON_DELIVERING",
            "SUCCESS_DELIVERY", "FAIL_DELIVERY", "WARRANTY_IN_PROGRESS"})
    @DisplayName("Đơn đã vào sản xuất hoặc sau đó: 409 MSG-DE-02 có mã đơn, không lưu")
    void orderInProductionCannotBeRecalled(OrderStatusCode code) throws Exception {
        moveTo(code);

        expectRefused(recall(branchAccount(), REASON), 409, "RECALL_PRODUCTION_STARTED",
                "Order 80001-RX-0001 is already in process and can no longer be recalled. "
                        + "Please contact CS for support.");
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = OrderStatusCode.class, names = {"RETURNED", "CANCELLED"})
    @DisplayName("Đơn Returned hoặc Cancelled: 409 MSG-CM-28, không lưu")
    void closedOrderCannotBeRecalled(OrderStatusCode code) throws Exception {
        moveTo(code);

        expectRefused(recall(branchAccount(), REASON), 409, "ORDER_STATUS_CHANGE_NOT_ALLOWED",
                "This change is not allowed for " + order.getOrderStatus().getName() + ".");
    }

    @Test
    @DisplayName("Đơn chưa có thời điểm gửi: 409, không lưu")
    void orderNeverSubmittedCannotBeRecalled() throws Exception {
        order.setSubmittedAt(null);
        moveTo(OrderStatusCode.PENDING);

        expectRefused(recall(branchAccount(), REASON), 409, "ORDER_STATUS_CHANGE_NOT_ALLOWED",
                "This change is not allowed for " + order.getOrderStatus().getName() + ".");
    }

    @Test
    @DisplayName("Đơn bảo hành miễn phí -BH do hệ thống tạo: 409, không lưu")
    void freeWarrantyOrderCannotBeRecalled() throws Exception {
        linkWarranty(WarrantyResult.FREE);

        expectRefused(recall(branchAccount(), REASON), 409, "ORDER_STATE_CHANGED",
                "Order status has changed. Please reload and try again.");
    }

    @Test
    @DisplayName("Đơn bảo hành có tính phí: thu hồi được như đơn thường")
    void chargeableWarrantyOrderCanBeRecalled() throws Exception {
        linkWarranty(WarrantyResult.CHARGEABLE);

        recall(branchAccount(), REASON).andExpect(status().isCreated());

        assertThat(onlyRecall().getStatus()).isEqualTo(RecallRequestStatus.PENDING);
    }

    // ----- Scope and permission -----

    @Test
    @DisplayName("Branch gửi cho đơn của chi nhánh khác cùng đại lý: 403 MSG-CM-23, không lưu")
    void otherBranchIsRefused() throws Exception {
        expectForbidden(recall(
                principal(branchUser.getId(), dealer.getId(), branch.getId() + 999, "BRANCH"), REASON));
    }

    @Test
    @DisplayName("Head Office gửi cho đơn của đại lý khác: 403 MSG-CM-23, không lưu")
    void otherDealerIsRefused() throws Exception {
        expectForbidden(recall(principal(headOfficeUser.getId(), dealer.getId() + 999, null, "DEALER"), REASON));
    }

    @Test
    @DisplayName("Sales chưa từng được giao đại lý: 403 MSG-CM-23, không lưu")
    void unassignedSalesIsRefused() throws Exception {
        expectForbidden(recall(principal(csUser.getId(), null, null, "SALES"), REASON));
    }

    @Test
    @DisplayName("Sales đã hết hạn phụ trách đại lý: 403 MSG-CM-23, không lưu")
    void salesWhoLeftTheDealerIsRefused() throws Exception {
        SalesAssignment assignment = assignments.findAll().stream()
                .filter(row -> row.getDealer().getId().equals(dealer.getId())).findFirst().orElseThrow();
        assignment.setEndAt(LocalDateTime.of(2026, 12, 1, 8, 0));
        assignments.saveAndFlush(assignment);
        reload();

        expectForbidden(recall(sales(), REASON));
    }

    @ParameterizedTest(name = "{0}, dealer={1}")
    @CsvSource({"BRANCH,true", "BRANCH,false", "DEALER,false"})
    @DisplayName("Tài khoản chưa gắn chi nhánh hoặc đại lý: 403 MSG-CM-23, không lưu")
    void accountWithoutDealerOrBranchIsRefused(String role, boolean hasDealer) throws Exception {
        Long branchId = "BRANCH".equals(role) && !hasDealer ? branch.getId() : null;

        expectForbidden(recall(
                principal(branchUser.getId(), hasDealer ? dealer.getId() : null, branchId, role), REASON));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"CS", "LAB_LEADER", "ADMIN"})
    @DisplayName("Role khác Dealer, Branch, Sales: 403, không lưu")
    void otherRolesAreRefused(String role) throws Exception {
        expectForbidden(recall(principal(csUser.getId(), null, null, role), REASON));
    }

    @Test
    @DisplayName("Service tự kiểm tra role, không chỉ dựa vào controller: CS gọi thẳng bị FORBIDDEN")
    void serviceChecksTheRoleItself() {
        UserPrincipal cs = principal(csUser.getId(), null, null, "CS");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cs, null, cs.getAuthorities()));

        assertThatThrownBy(() -> orderService.requestRecall(order.getId(), REASON))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThat(recalls.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Chưa đăng nhập: 401, không lưu")
    void anonymousCallerIsRefused() throws Exception {
        mvc.perform(request(order.getId(), Map.of("reason", REASON))).andExpect(status().isUnauthorized());

        assertThat(recalls.findAll()).isEmpty();
    }

    @ParameterizedTest(name = "deleted: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("Đơn không tồn tại hoặc đã xoá mềm: 404 MSG-CM-24, không lưu")
    void missingOrderIsNotFound(boolean deleted) throws Exception {
        if (deleted) {
            order.setDeleted(true);
            saveOrder();
        }
        long id = deleted ? order.getId() : 99999999L;

        expectRefused(mvc.perform(request(id, Map.of("reason", REASON)).with(user(branchAccount()))), 404,
                "RESOURCE_NOT_FOUND", "The record does not exist or you do not have access to it.");
    }

    // ----- Reason -----

    @ParameterizedTest(name = "reason=[{0}]")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("Lý do thiếu, rỗng hoặc chỉ có khoảng trắng: 400, MSG-CM-02 dưới ô lý do, không lưu")
    void reasonIsRequired(String reason) throws Exception {
        expectFieldError(recall(branchAccount(), reason), "reason", "The reason field is required.");
    }

    @Test
    @DisplayName("Không gửi nội dung yêu cầu: 400, không lưu")
    void missingBodyIsRefused() throws Exception {
        mvc.perform(post("/api/v1/rx-orders/" + order.getId() + "/recall-requests").with(user(branchAccount()))
                .contentType(MediaType.APPLICATION_JSON)).andExpect(status().isBadRequest());

        assertThat(recalls.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Lý do đúng 255 ký tự (tiếng Việt): lưu đủ")
    void reasonOfTheMaximumLengthIsSaved() throws Exception {
        String reason = "ệ".repeat(255);

        recall(branchAccount(), reason).andExpect(status().isCreated());

        assertThat(onlyRecall().getReason()).isEqualTo(reason);
    }

    @Test
    @DisplayName("Lý do 256 ký tự: 400, MSG-CM-08 dưới ô lý do, không lưu")
    void reasonOverTheMaximumLengthIsRefused() throws Exception {
        expectFieldError(recall(branchAccount(), "a".repeat(256)), "reason",
                "Exceeds the maximum length of 255 characters.");
    }

    @Test
    @DisplayName("Lý do có khoảng trắng hai đầu: lưu phần đã cắt")
    void reasonIsTrimmed() throws Exception {
        recall(branchAccount(), "  " + REASON + "  ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reason").value(REASON));

        assertThat(onlyRecall().getReason()).isEqualTo(REASON);
    }

    // ----- Duplicate, save error -----

    @Test
    @DisplayName("Đơn đã có yêu cầu đang chờ: 409 MSG-DE-03 có mã đơn, không tạo yêu cầu thứ hai")
    void secondPendingRequestIsRefused() throws Exception {
        savedRecall(RecallRequestStatus.PENDING);

        recall(headOffice(), REASON).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RECALL_ALREADY_PENDING"))
                .andExpect(jsonPath("$.message")
                        .value("Order 80001-RX-0001 already has a recall request in progress."));

        assertThat(onlyRecall().getReason()).isEqualTo("Earlier request");
    }

    @Test
    @DisplayName("Lưu lỗi: MSG-DE-05, không lộ lỗi hệ thống, không báo CS/Lab")
    void saveFailureShowsTheRecallMessage() throws Exception {
        doThrow(new DataAccessResourceFailureException("connection lost")).when(recallStore).save(any());

        expectRefused(recall(branchAccount(), REASON), 500, "RECALL_SAVE_FAILED",
                "Unable to send the recall request. Please try again.");
        commit();

        verifyNoInteractions(emailService);
    }

    // ----- submitRecallRequest -----

    @ParameterizedTest(name = "order exists: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("Bước lưu: đơn hoặc tài khoản gửi không còn thì báo không tìm thấy, không lưu")
    void savingNeedsTheOrderAndTheRequester(boolean orderExists) {
        long orderId = orderExists ? order.getId() : 99999999L;
        long requesterId = orderExists ? 99999999L : branchUser.getId();

        assertThatThrownBy(() -> operationService.submitRecallRequest(orderId, REASON, requesterId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(recalls.findAll()).isEmpty();
    }

    // ----- Helpers -----

    private MockHttpServletRequestBuilder request(long orderId, Map<String, Object> body) throws Exception {
        return post("/api/v1/rx-orders/" + orderId + "/recall-requests")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    private ResultActions recall(UserPrincipal caller, String reason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("reason", reason);
        return mvc.perform(request(order.getId(), body).with(user(caller)));
    }

    private void expectRefused(ResultActions result, int httpStatus, String code, String message) throws Exception {
        result.andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").value(message));
        assertThat(recalls.findAll()).isEmpty();
    }

    private void expectForbidden(ResultActions result) throws Exception {
        expectRefused(result, 403, "FORBIDDEN", FORBIDDEN_MESSAGE);
    }

    private void expectFieldError(ResultActions result, String field, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", contains(field)))
                .andExpect(jsonPath("$.errors[*].message", contains(message)));
        assertThat(recalls.findAll()).isEmpty();
    }

    /** The test transaction is rolled back, so the work planned for after the commit is run here. */
    private static void commit() {
        List.copyOf(TransactionSynchronizationManager.getSynchronizations())
                .forEach(TransactionSynchronization::afterCommit);
    }

    private RecallRequest onlyRecall() {
        List<RecallRequest> all = recalls.findAll();
        assertThat(all).hasSize(1);
        return all.getFirst();
    }

    private void savedRecall(RecallRequestStatus status) {
        em.persist(RecallRequest.builder().rxOrder(em.getReference(RxOrder.class, order.getId()))
                .reason("Earlier request").status(status)
                .requestedBy(em.getReference(User.class, branchUser.getId())).build());
        reload();
    }

    private void moveTo(OrderStatusCode code) {
        order.setOrderStatus(statuses.findByCode(code.name()).orElseGet(() -> statuses.saveAndFlush(
                OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name()).build())));
        saveOrder();
    }

    private void linkWarranty(WarrantyResult result) {
        OrderItem line = OrderItem.builder().rxOrder(em.getReference(RxOrder.class, order.getId())).lineNo(1)
                .lensProduct(OrderDetailTest.persistLens(em)).unitPrice(new BigDecimal("1"))
                .lineTotal(new BigDecimal("1")).build();
        em.persist(line);
        WarrantyRequest claim = WarrantyRequest.builder().requestCode("YC-803").orderItem(line).eye(WarrantyEye.R)
                .defectGroup(em.merge(DefectGroup.builder().id(801L).code("G801").name("Scratch").build()))
                .description("Scratched").warrantyResult(result)
                .requestedBy(em.getReference(User.class, branchUser.getId())).build();
        em.persist(claim);
        order.setWarrantyRequest(claim);
        saveOrder();
    }

    private void saveOrder() {
        order = orders.saveAndFlush(order);
        reload();
    }

    private void reload() {
        em.flush();
        em.clear();
    }

    private UserPrincipal sales() {
        return principal(salesUser.getId(), null, null, "SALES");
    }
}
