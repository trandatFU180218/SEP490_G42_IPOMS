package vn.ipoms.controller.order;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import jakarta.persistence.EntityManager;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.ServiceGroup;
import vn.ipoms.entity.catalog.VisionZone;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderAdditionalService;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.RxOrderStageId;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.security.UserPrincipal;

/** UC-DE-02 View Order Detail: content of GET /rx-orders/{id} and the delivery proof photo. */
class OrderDetailTest extends RoleDataFixture {

    private static final String NOT_FOUND_MESSAGE =
            "The record does not exist or you do not have access to it.";

    @Autowired private EntityManager em;
    @Autowired private FileStorageService fileStorage;

    private User csUser;
    private LensProduct lens;
    private AdditionalService tinting;
    private AdditionalService mirror;
    private OrderItem firstPair;
    private OrderItem secondLine;

    /** Line 1: a pair (R and L differ, tinting); line 2: one right lens (mirror). Saved in reverse order. */
    @BeforeEach
    void addLensLines() {
        csUser = User.builder().username("t-cs-801").passwordHash("x").status(UserAccountStatus.ACTIVE).build();
        em.persist(csUser);
        em.persist(Employee.builder().employeeCode("NV802").fullName("CS 802").department("CS").user(csUser).build());
        lens = persistLens(em);
        ServiceGroup group = ServiceGroup.builder().name("T group 801").build();
        em.persist(group);
        tinting = persistService(group, "T80101", "Tinting");
        mirror = persistService(group, "T80102", "Mirror coating");

        secondLine = OrderItem.builder().rxOrder(order).lineNo(2).lensProduct(lens).pairType(PairType.SINGLE)
                .unitPrice(new BigDecimal("250000")).lineTotal(new BigDecimal("250000")).build();
        secondLine.addEye(OrderEye.builder().side(EyeSide.R).sph(new BigDecimal("-3.00")).build());
        em.persist(secondLine);
        firstPair = OrderItem.builder().rxOrder(order).lineNo(1).lensProduct(lens).quantity(2)
                .unitPrice(new BigDecimal("400000")).lineTotal(new BigDecimal("800000")).build();
        firstPair.addEye(OrderEye.builder().side(EyeSide.L).sph(new BigDecimal("-2.25")).build());
        firstPair.addEye(OrderEye.builder().side(EyeSide.R).sph(new BigDecimal("-1.50"))
                .cyl(new BigDecimal("-0.75")).axis(90).addPower(new BigDecimal("2.00")).pdFar(new BigDecimal("31.5"))
                .pdNear(new BigDecimal("29.5")).decentration(new BigDecimal("1.5")).base(new BigDecimal("4.00"))
                .dia(70).build());
        em.persist(firstPair);
        em.persist(OrderItemService.builder().orderItem(firstPair).additionalService(tinting)
                .unitPrice(new BigDecimal("100000")).build());
        em.persist(OrderItemService.builder().orderItem(secondLine).additionalService(mirror)
                .unitPrice(new BigDecimal("60000")).build());
        reload();
    }

    // ----- Scope and errors -----

    @Test
    @DisplayName("Đơn không tồn tại và đơn đã xoá mềm: 404, cùng một thông báo MSG-CM-24")
    void missingOrDeletedOrderIsNotFound() throws Exception {
        expectNotFound(mvc.perform(get("/api/v1/rx-orders/99999999").with(user(branchAccount()))));

        order.setDeleted(true);
        saveOrder();

        expectNotFound(detail(branchAccount()));
    }

    @Test
    @DisplayName("Đơn ngoài phạm vi (Branch khác, Head Office khác, Sales không được giao): 404, cùng MSG-CM-24")
    void orderOutsideTheScopeAnswersTheSameMessage() throws Exception {
        expectNotFound(detail(principal(headOfficeUser.getId(), dealer.getId(), branch.getId() + 999, "BRANCH")));
        expectNotFound(detail(principal(headOfficeUser.getId(), dealer.getId() + 999, null, "DEALER")));
        expectNotFound(detail(principal(csUser.getId(), null, null, "SALES")));
    }

    @Test
    @DisplayName("Chưa đăng nhập: 401; role không được xem đơn (WORKER, ADMIN): 403; tài khoản chưa gắn đại lý: 403")
    void callersWithoutAccessAreRefused() throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId())).andExpect(status().isUnauthorized());
        detail(staff("WORKER")).andExpect(status().isForbidden());
        detail(staff("ADMIN")).andExpect(status().isForbidden());
        detail(principal(branchUser.getId(), null, null, "BRANCH")).andExpect(status().isForbidden());
    }

    // ----- Order, lens lines, eyes, services -----

    @Test
    @DisplayName("Thông tin chung: mã, trạng thái, đại lý, chi nhánh, Sales, ngày gửi")
    void showsTheOrderHeader() throws Exception {
        order.setSalesEmployee(employees.findByUserId(salesUser.getId()).orElseThrow());
        saveOrder();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value("80001-RX-0001"))
                .andExpect(jsonPath("$.data.status").value("RECEIVED"))
                .andExpect(jsonPath("$.data.dealerName").value("Dai ly 801"))
                .andExpect(jsonPath("$.data.branchName").value("Chi nhanh Cau Giay"))
                .andExpect(jsonPath("$.data.salesName").value("Sales 801"))
                .andExpect(jsonPath("$.data.submittedAt").value("2026-12-20T09:00:00"));
    }

    @Test
    @DisplayName("Đơn của Head Office không có chi nhánh, chưa gán Sales: vẫn mở được, hai ô để trống")
    void orderWithoutBranchAndSalesOpens() throws Exception {
        order.setBranch(null);
        saveOrder();

        detail(headOffice()).andExpect(status().isOk())
                .andExpect(absent("$.data.branchId"))
                .andExpect(absent("$.data.branchName"))
                .andExpect(absent("$.data.salesName"));
    }

    @Test
    @DisplayName("Hai mắt khác thông số: R trước L, đúng số từng bên; thông số bỏ trống không gây lỗi")
    void eyesKeepTheirOwnValues() throws Exception {
        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].eyes[*].side", contains("R", "L")))
                .andExpect(jsonPath("$.data.items[0].eyes[0].sph").value(-1.5))
                .andExpect(jsonPath("$.data.items[0].eyes[0].cyl").value(-0.75))
                .andExpect(jsonPath("$.data.items[0].eyes[0].axis").value(90.0))
                .andExpect(jsonPath("$.data.items[0].eyes[0].add").value(2.0))
                .andExpect(jsonPath("$.data.items[0].eyes[0].pdFar").value(31.5))
                .andExpect(jsonPath("$.data.items[0].eyes[0].pdNear").value(29.5))
                .andExpect(jsonPath("$.data.items[0].eyes[0].decentration").value(1.5))
                .andExpect(jsonPath("$.data.items[0].eyes[0].base").value(4.0))
                .andExpect(jsonPath("$.data.items[0].eyes[0].dia").value(70.0))
                .andExpect(jsonPath("$.data.items[0].eyes[0].quantity").value(2))
                .andExpect(jsonPath("$.data.items[0].eyes[1].sph").value(-2.25))
                .andExpect(absent("$.data.items[0].eyes[1].axis"))
                .andExpect(absent("$.data.items[0].eyes[1].dia"));
    }

    @Test
    @DisplayName("Đơn chỉ đặt một mắt: dòng đó chỉ có mắt R, không lỗi")
    void oneEyeLineHasOneEye() throws Exception {
        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[1].pairType").value("SINGLE"))
                .andExpect(jsonPath("$.data.items[1].eyes[*].side", contains("R")));
    }

    @Test
    @DisplayName("Nhiều cặp: xếp theo số dòng, dịch vụ đúng cặp, dịch vụ cấp đơn nằm riêng")
    void servicesStayOnTheirLine() throws Exception {
        orderLevelService();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].id").value(firstPair.getId()))
                .andExpect(jsonPath("$.data.items[0].lensName").value("Lens 801"))
                .andExpect(jsonPath("$.data.items[0].services[*].serviceName", contains("Tinting")))
                .andExpect(jsonPath("$.data.items[1].services[*].serviceName", contains("Mirror coating")))
                .andExpect(jsonPath("$.data.additionalServices[*].unitPrice", contains(30000)));
    }

    // ----- Prices -----

    @Test
    @DisplayName("Bảng giá đổi sau khi đặt: đơn vẫn hiện giá lẻ lúc đặt của tròng và dịch vụ")
    void pricesAreThoseOfTheOrderTime() throws Exception {
        em.find(LensProduct.class, lens.getId()).setRetailPricePair(new BigDecimal("999000"));
        em.find(AdditionalService.class, tinting.getId()).setRetailPrice(new BigDecimal("888000"));
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(400000))
                .andExpect(jsonPath("$.data.items[0].lineTotal").value(800000))
                .andExpect(jsonPath("$.data.items[0].services[0].unitPrice").value(100000))
                .andExpect(jsonPath("$.data.retailTotal").value(1000000));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"CS", "LAB_LEADER", "QC"})
    @DisplayName("CS, Lab Leader, QC: không có giá của tròng, dịch vụ và đơn")
    void internalRolesSeeNoPrice(String role) throws Exception {
        orderLevelService();
        detail(staff(role)).andExpect(status().isOk())
                .andExpect(absent("$.data.items[0].unitPrice"))
                .andExpect(absent("$.data.items[0].lineTotal"))
                .andExpect(absent("$.data.items[0].services[0].unitPrice"))
                .andExpect(jsonPath("$.data.additionalServices[0].serviceName").value("Tinting"))
                .andExpect(absent("$.data.additionalServices[0].unitPrice"))
                .andExpect(absent("$.data.retailTotal"))
                .andExpect(absent("$.data.total"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"CS,LW-801", "LAB_LEADER,LW-801", "QC,", "SALES,", "BRANCH,"})
    @DisplayName("Mã LensWare chỉ hiện cho CS và Lab Leader")
    void lensWareCodeIsForCsAndLabLeader(String role, String expected) throws Exception {
        UserPrincipal caller = switch (role) {
            case "SALES" -> sales();
            case "BRANCH" -> branchAccount();
            default -> staff(role);
        };
        detail(caller).andExpect(status().isOk())
                .andExpect(expected == null
                        ? absent("$.data.items[0].lwCode")
                        : jsonPath("$.data.items[0].lwCode").value(expected));
    }

    // ----- On hold, returned -----

    @ParameterizedTest(name = "holdCredit={0}, holdDiscount={1}")
    @CsvSource({"true,false", "false,true", "true,true"})
    @DisplayName("Đơn Pending bị giữ: hiện đúng một hoặc cả hai cờ On Hold")
    void showsTheHoldFlags(boolean holdCredit, boolean holdDiscount) throws Exception {
        hold(holdCredit, holdDiscount);

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.holdCredit").value(holdCredit))
                .andExpect(jsonPath("$.data.holdDiscount").value(holdDiscount));
    }

    @ParameterizedTest(name = "holdCredit={0}, holdDiscount={1}, submitted={2}")
    @CsvSource({"true,false,true", "false,true,true", "false,false,false"})
    @DisplayName("CS mở đơn đang bị giữ hoặc chưa gửi: 404")
    void csCannotOpenAnUnreleasedOrder(boolean holdCredit, boolean holdDiscount, boolean submitted) throws Exception {
        if (!submitted) {
            order.setSubmittedAt(null);
        }
        hold(holdCredit, holdDiscount);

        expectNotFound(detail(staff("CS")));
    }

    @Test
    @DisplayName("Đơn bị trả lại: hiện lý do trả lại mới nhất; trạng thái khác không có lý do")
    void returnedOrderShowsTheLatestReason() throws Exception {
        detail(branchAccount()).andExpect(absent("$.data.returnReason"));

        OrderStatus returned = moveTo(OrderStatusCode.RETURNED);
        history(returned, "Sai AXIS");
        history(returned, "Thieu PD");
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.returnReason").value("Thieu PD"));
    }

    // ----- Deliveries -----

    @Test
    @DisplayName("Đơn mới, chưa giao, không có yêu cầu thu hồi: hai phần để trống")
    void newOrderHasNoDeliveryAndNoRecall() throws Exception {
        recalls.deleteAll();
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveries", empty()))
                .andExpect(jsonPath("$.data.recallRequests", empty()))
                .andExpect(jsonPath("$.data.photos", empty()));
    }

    @Test
    @DisplayName("Đã giao thành công: mã giao, cách giao, đơn vị giao, vận đơn, thời gian, ảnh, người ghi nhận")
    void deliveredOrderShowsItsDelivery() throws Exception {
        Delivery delivery = deliver(DeliveryStatus.SUCCESS, "GH-801", null);
        Attachment proof = proofPhoto(delivery, "image/jpeg");
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveries", hasSize(1)))
                .andExpect(jsonPath("$.data.deliveries[0].shipmentNo").value("GH-801"))
                .andExpect(jsonPath("$.data.deliveries[0].deliveryMethod").value("CARRIER"))
                .andExpect(jsonPath("$.data.deliveries[0].shipperName").value("GHN"))
                .andExpect(jsonPath("$.data.deliveries[0].waybillNo").value("VD-801"))
                .andExpect(jsonPath("$.data.deliveries[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.deliveries[0].deliveredAt").value("2026-12-25T15:30:00"))
                .andExpect(jsonPath("$.data.deliveries[0].recordedByName").value("CS 802"))
                .andExpect(jsonPath("$.data.deliveries[0].dispatchedByName").value("CS 802"))
                .andExpect(jsonPath("$.data.deliveries[0].items[0].pairQty").value(2))
                .andExpect(jsonPath("$.data.deliveries[0].proofPhotos[0].id").value(proof.getId()));
    }

    @Test
    @DisplayName("Giao thất bại rồi giao lại: lần mới đứng trước, lần thất bại có lý do")
    void failedDeliveryShowsTheReason() throws Exception {
        deliver(DeliveryStatus.FAILED, "GH-801", "Khach khong nghe may");
        Delivery second = deliver(DeliveryStatus.ON_DELIVERING, "GH-802", null);
        second.setConfirmedBy(null);
        second.setDeliveredAt(null);
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveries[*].shipmentNo", contains("GH-802", "GH-801")))
                .andExpect(absent("$.data.deliveries[0].recordedByName"))
                .andExpect(absent("$.data.deliveries[0].deliveredAt"))
                .andExpect(jsonPath("$.data.deliveries[0].proofPhotos", empty()))
                .andExpect(jsonPath("$.data.deliveries[1].status").value("FAILED"))
                .andExpect(jsonPath("$.data.deliveries[1].failReason").value("Khach khong nghe may"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ACCOUNTANT", "DIRECTOR", "LAB_LEADER", "QC"})
    @DisplayName("Kế toán, Giám đốc, Lab Leader, QC: không nhận thông tin giao hàng")
    void otherRolesReceiveNoDelivery(String role) throws Exception {
        deliver(DeliveryStatus.SUCCESS, "GH-801", null);
        reload();

        detail(staff(role)).andExpect(status().isOk())
                .andExpect(result -> absentOrEmpty(result.getResponse().getContentAsString(), "deliveries"));
    }

    // ----- Recall requests -----

    @Test
    @DisplayName("Thu hồi: lý do, trạng thái, người yêu cầu (tên đăng nhập nếu không là nhân viên), người xử lý")
    void showsTheRecallRequest() throws Exception {
        RecallRequest recall = recalls.findAll().getFirst();
        recall.setStatus(RecallRequestStatus.DECLINED);
        recall.setDecidedBy(em.getReference(User.class, csUser.getId()));
        recall.setDecisionNote("Da san xuat");
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recallRequests", hasSize(1)))
                .andExpect(jsonPath("$.data.recallRequests[0].reason").value("Khach doi y"))
                .andExpect(jsonPath("$.data.recallRequests[0].status").value("DECLINED"))
                .andExpect(jsonPath("$.data.recallRequests[0].requestedByName").value("t-br-801"))
                .andExpect(jsonPath("$.data.recallRequests[0].decidedByName").value("CS 802"))
                .andExpect(jsonPath("$.data.recallRequests[0].decisionNote").value("Da san xuat"));
    }

    @Test
    @DisplayName("Người xử lý thu hồi không có hồ sơ nhân viên: hiện tên đăng nhập, giống người yêu cầu")
    void recallDeciderWithoutEmployeeShowsTheUsername() throws Exception {
        RecallRequest recall = recalls.findAll().getFirst();
        recall.setStatus(RecallRequestStatus.DECLINED);
        recall.setDecidedBy(em.getReference(User.class, headOfficeUser.getId()));
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recallRequests[0].decidedByName").value("t-ho-801"));
    }

    // ----- Production progress -----

    @Test
    @DisplayName("Đại lý thấy công đoạn của từng cặp (dừng hiện là đang chạy), không thấy mã JOB; Lab Leader thấy đủ")
    void dealerSeesStageNamesOnly() throws Exception {
        ProductionStage stage = stage(801L, "Surfacing 801");
        orderStage(stage);
        ProductionJob job = job(firstPair, "JOB-801", 1, true, ProductionJobStatus.STOPPED);
        execution(job, stage, 1, StageExecutionStatus.STOPPED);
        reload();

        for (UserPrincipal caller : new UserPrincipal[] {branchAccount(), headOffice()}) {
            detail(caller).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.stages[0].stageName").value("Surfacing 801"))
                    .andExpect(jsonPath("$.data.stages[0].jobs[0].itemId").value(firstPair.getId()))
                    .andExpect(jsonPath("$.data.stages[0].jobs[0].status").value("IN_PROCESS"))
                    .andExpect(absent("$.data.stages[0].jobs[0].jobNumber"))
                    .andExpect(absent("$.data.items[0].jobNo"));
        }
        detail(staff("LAB_LEADER")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stages[0].jobs[0].jobNumber").value("JOB-801"))
                .andExpect(jsonPath("$.data.stages[0].jobs[0].status").value("STOPPED"));
    }

    @Test
    @DisplayName("Đơn đã chọn công đoạn nhưng chưa tạo JOB: đại lý thấy tên công đoạn, chưa có tiến độ")
    void stagesWithoutJobHaveNoProgress() throws Exception {
        orderStage(stage(801L, "Surfacing 801"));
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stages[0].stageName").value("Surfacing 801"))
                .andExpect(jsonPath("$.data.stages[0].jobs", empty()));
    }

    @ParameterizedTest(name = "R {0}, L {1}")
    @CsvSource({"IN_PROCESS,", "IN_PROCESS,FINISHED"})
    @DisplayName("Làm lại một mắt hoặc cả hai mắt: còn một mắt chưa xong thì cặp đó vẫn hiện đang chạy")
    void eyeReworkKeepsTheStageRunning(StageExecutionStatus right, StageExecutionStatus left) throws Exception {
        ProductionStage stage = stage(801L, "Surfacing 801");
        orderStage(stage);
        ProductionJob job = job(firstPair, "JOB-801", 1, true, ProductionJobStatus.ACTIVE);
        execution(job, stage, 1, StageExecutionStatus.FINISHED);
        eyeRework(job, stage, "R", right);
        if (left != null) {
            eyeRework(job, stage, "L", left);
        }
        reload();

        detail(branchAccount()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stages[0].jobs", hasSize(1)))
                .andExpect(jsonPath("$.data.stages[0].jobs[0].status").value("IN_PROCESS"));
    }

    @ParameterizedTest(name = "JOB {0}, công đoạn {1} / {2} → {3}")
    @CsvSource({
            "ACTIVE,FINISHED,IN_PROCESS,Polishing 802",
            "ACTIVE,FINISHED,NOT_STARTED,Polishing 802",
            "STOPPED,STOPPED,NOT_STARTED,Surfacing 801",
            "STOPPED,FINISHED,NOT_STARTED,Polishing 802",
            "COMPLETED,FINISHED,FINISHED,Polishing 802"})
    @DisplayName("Sales và CS thấy JOB đang hiệu lực và công đoạn hiện tại của từng cặp")
    void salesAndCsSeeTheCurrentStage(ProductionJobStatus jobStatus, StageExecutionStatus first,
            StageExecutionStatus second, String expectedStage) throws Exception {
        ProductionJob job = job(firstPair, "JOB-802", 2, true, jobStatus);
        job(firstPair, "JOB-801", 1, false, ProductionJobStatus.STOPPED);
        execution(job, stage(801L, "Surfacing 801"), 1, first);
        execution(job, stage(802L, "Polishing 802"), 2, second);
        reload();

        for (UserPrincipal caller : new UserPrincipal[] {sales(), staff("CS")}) {
            detail(caller).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].jobNo").value("JOB-802"))
                    .andExpect(jsonPath("$.data.items[0].jobStatus").value(jobStatus.name()))
                    .andExpect(jsonPath("$.data.items[0].stageName").value(expectedStage))
                    .andExpect(absent("$.data.items[1].jobNo"));
        }
    }

    @Test
    @DisplayName("JOB làm lại thay JOB cũ: lấy JOB đang hiệu lực; chưa có lượt công đoạn thì công đoạn để trống")
    void activeJobWinsAndMayHaveNoStageYet() throws Exception {
        job(firstPair, "JOB-801", 1, false, ProductionJobStatus.STOPPED);
        job(firstPair, "JOB-802", 2, true, ProductionJobStatus.ACTIVE);
        reload();

        detail(sales()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].jobNo").value("JOB-802"))
                .andExpect(absent("$.data.items[0].stageName"));
    }

    // ----- CS extras -----

    @Test
    @DisplayName("CS: đơn thường lấy phiếu bảo hành của chính nó, đơn bảo hành lấy phiếu của đơn gốc")
    void csSeesTheWarrantyTicket() throws Exception {
        WarrantyTicket ticket = WarrantyTicket.builder().ticketCode("BH-801")
                .rxOrder(em.getReference(RxOrder.class, order.getId())).build();
        em.persist(ticket);
        DefectGroup group = em.merge(DefectGroup.builder().id(801L).code("G801").name("Scratch").build());
        WarrantyRequest request = WarrantyRequest.builder().requestCode("YC-801")
                .orderItem(em.getReference(OrderItem.class, firstPair.getId())).eye(WarrantyEye.R).defectGroup(group)
                .description("Scratched").requestedBy(em.getReference(User.class, branchUser.getId())).build();
        em.persist(request);
        RxOrder warrantyOrder = orders.saveAndFlush(RxOrder.builder().orderCode("80001-RX-0002").dealer(dealer)
                .branch(branch).createdBy(branchUser.getId()).orderSource(OrderSource.DEALER)
                .orderStatus(order.getOrderStatus()).submittedAt(LocalDateTime.of(2026, 12, 22, 9, 0))
                .warrantyRequest(request).build());
        reload();

        detail(staff("CS")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warrantyTicketId").value(ticket.getId()));
        mvc.perform(get("/api/v1/rx-orders/" + warrantyOrder.getId()).with(user(staff("CS"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warrantyTicketId").value(ticket.getId()));
        detail(branchAccount()).andExpect(absent("$.data.warrantyTicketId"));
    }

    @Test
    @DisplayName("CS thấy báo cáo không sản xuất được kèm tên người báo; người báo không phải nhân viên thì tên trống")
    void csSeesTheCannotProduceReport() throws Exception {
        CannotProduceReport report = CannotProduceReport.builder()
                .rxOrder(em.getReference(RxOrder.class, order.getId()))
                .orderItem(em.getReference(OrderItem.class, firstPair.getId()))
                .reasonCategory(em.merge(ReasonCategory.builder().id(801L).name("No blank 801").build()))
                .explanation("Het phoi").createdBy(csUser.getId()).build();
        em.persist(report);
        reload();

        detail(staff("CS")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cannotProduce.reasonCategoryName").value("No blank 801"))
                .andExpect(jsonPath("$.data.cannotProduce.orderItemId").value(firstPair.getId()))
                .andExpect(jsonPath("$.data.cannotProduce.createdByName").value("CS 802"));
        detail(branchAccount()).andExpect(absent("$.data.cannotProduce"));

        em.remove(em.find(CannotProduceReport.class, report.getId()));
        em.persist(CannotProduceReport.builder().rxOrder(em.getReference(RxOrder.class, order.getId()))
                .reasonCategory(em.find(ReasonCategory.class, 801L)).explanation("Het phoi")
                .createdBy(branchUser.getId()).build());
        reload();

        detail(staff("CS")).andExpect(status().isOk())
                .andExpect(absent("$.data.cannotProduce.orderItemId"))
                .andExpect(absent("$.data.cannotProduce.createdByName"));
    }

    @Test
    @DisplayName("CS: đơn chờ phôi có ngày phôi về và ghi chú")
    void csSeesTheWaitingBlankNote() throws Exception {
        order.setExpectedBlankDate(LocalDate.of(2026, 12, 30));
        OrderStatus waiting = moveTo(OrderStatusCode.WAITING_BLANK);
        history(waiting, "Cho nhap phoi 1.67");
        reload();

        detail(staff("CS")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expectedBlankDate").value("2026-12-30"))
                .andExpect(jsonPath("$.data.waitingBlankNote").value("Cho nhap phoi 1.67"));
    }

    // ----- Delivery proof photo (alternative flow 3.3) -----

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"image/jpeg", "image/png", "image/webp"})
    @DisplayName("Mở ảnh giao hàng jpeg / png / webp: trả đúng ảnh")
    void opensTheProofPhoto(String mimeType) throws Exception {
        Delivery delivery = deliver(DeliveryStatus.SUCCESS, "GH-801", null);
        Attachment proof = proofPhoto(delivery, mimeType);
        reload();

        proof(branchAccount(), delivery.getId(), proof.getId()).andExpect(status().isOk())
                .andExpect(content().contentType(mimeType))
                .andExpect(content().bytes(new byte[] {1, 2, 3}));
        proof(staff("CS"), delivery.getId(), proof.getId()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Ảnh giao hàng không thuộc đơn, không có, hoặc không phải ảnh: 404")
    void proofPhotoThatDoesNotFitIsNotFound() throws Exception {
        Delivery delivery = deliver(DeliveryStatus.SUCCESS, "GH-801", null);
        Attachment pdf = proofPhoto(delivery, "application/pdf");
        reload();

        expectNotFound(proof(branchAccount(), delivery.getId() + 999, pdf.getId()));
        expectNotFound(proof(branchAccount(), delivery.getId(), 99999999L));
        expectNotFound(proof(branchAccount(), delivery.getId(), pdf.getId()));
    }

    @Test
    @DisplayName("Ảnh giao hàng của đơn ngoài phạm vi, hoặc CS mở khi đơn đang bị giữ: 404")
    void proofPhotoFollowsTheOrderAccess() throws Exception {
        Delivery delivery = deliver(DeliveryStatus.SUCCESS, "GH-801", null);
        Attachment proof = proofPhoto(delivery, "image/jpeg");
        reload();

        expectNotFound(proof(principal(branchUser.getId(), dealer.getId(), branch.getId() + 999, "BRANCH"),
                delivery.getId(), proof.getId()));
        hold(true, false);
        expectNotFound(proof(staff("CS"), delivery.getId(), proof.getId()));
    }

    // ----- Order photo -----

    @ParameterizedTest(name = "holdCredit={0}, holdDiscount={1}")
    @CsvSource({"true,false", "false,true"})
    @DisplayName("CS mở ảnh đính kèm của đơn đang bị giữ: 404 như chi tiết đơn; Branch vẫn mở được")
    void csCannotOpenThePhotoOfAHeldOrder(boolean holdCredit, boolean holdDiscount) throws Exception {
        String url = fileStorage.store(
                new MockMultipartFile("file", "order.jpg", "image/jpeg", new byte[] {1, 2, 3}), "detail-test");
        Attachment photo = Attachment.builder().rxOrder(em.getReference(RxOrder.class, order.getId())).fileUrl(url)
                .fileName("order.jpg").mimeType("image/jpeg").fileSize(3)
                .uploadedBy(em.getReference(User.class, branchUser.getId())).build();
        em.persist(photo);
        reload();
        String path = "/api/v1/rx-orders/" + order.getId() + "/photos/" + photo.getId();
        mvc.perform(get(path).with(user(staff("CS")))).andExpect(status().isOk());

        hold(holdCredit, holdDiscount);

        mvc.perform(get(path).with(user(branchAccount()))).andExpect(status().isOk());
        expectNotFound(mvc.perform(get(path).with(user(staff("CS")))));
    }

    // ----- Credit status and debt (GBR-CM-25) -----

    @Test
    @DisplayName("Công nợ và tình trạng tín dụng: Head Office xem được ở /credit-status, Branch bị từ chối 403")
    void creditStatusIsForTheHeadOfficeOnly() throws Exception {
        String path = "/api/v1/dealers/" + dealer.getId() + "/credit-status";

        mvc.perform(get(path).with(user(headOffice()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentDebt").value(0))
                .andExpect(jsonPath("$.data.status").value("NORMAL"));
        mvc.perform(get(path).with(user(branchAccount()))).andExpect(status().isForbidden());
    }

    // ----- helpers -----

    private UserPrincipal sales() {
        return principal(salesUser.getId(), null, null, "SALES");
    }

    private ResultActions proof(UserPrincipal caller, Long deliveryId, Long photoId) throws Exception {
        return mvc.perform(get("/api/v1/rx-orders/" + order.getId() + "/deliveries/" + deliveryId + "/photos/"
                + photoId).with(user(caller)));
    }

    private static void expectNotFound(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(NOT_FOUND_MESSAGE))
                .andExpect(absent("$.data"));
    }

    private static void absentOrEmpty(String body, String field) {
        Object data = com.jayway.jsonpath.JsonPath.<java.util.Map<String, Object>>read(body, "$.data").get(field);
        if (data instanceof java.util.List<?> list && !list.isEmpty()) {
            throw new AssertionError("Expected no " + field + " but was: " + list);
        }
    }

    /** Writes the pending changes and drops the loaded entities, so the API reads everything from the database. */
    private void reload() {
        em.flush();
        em.clear();
    }

    private void saveOrder() {
        order = orders.saveAndFlush(order);
        reload();
    }

    private void hold(boolean credit, boolean discount) {
        moveTo(OrderStatusCode.PENDING);
        order.setHoldCredit(credit);
        order.setHoldDiscount(discount);
        saveOrder();
    }

    private OrderStatus moveTo(OrderStatusCode code) {
        OrderStatus target = statuses.findByCode(code.name()).orElseGet(() -> statuses.saveAndFlush(
                OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name()).build()));
        order.setOrderStatus(target);
        saveOrder();
        return em.getReference(OrderStatus.class, code.getId());
    }

    private void history(OrderStatus toStatus, String reason) {
        em.persist(OrderStatusHistory.builder().rxOrder(em.getReference(RxOrder.class, order.getId()))
                .toStatus(toStatus).reason(reason).build());
        em.flush();
    }

    private Delivery deliver(DeliveryStatus status, String shipmentNo, String failReason) {
        Delivery delivery = Delivery.builder().shipmentNo(shipmentNo).deliveryMethod("CARRIER").shipperName("GHN")
                .waybillNo("VD-801").status(status).createdBy(csUser.getId())
                .confirmedBy(em.getReference(User.class, csUser.getId()))
                .deliveredAt(LocalDateTime.of(2026, 12, 25, 15, 30)).failReason(failReason).build();
        em.persist(delivery);
        em.persist(DeliveryItem.builder().delivery(delivery)
                .orderItem(em.getReference(OrderItem.class, firstPair.getId())).pairQty(2).build());
        em.flush();
        return delivery;
    }

    private Attachment proofPhoto(Delivery delivery, String mimeType) {
        String url = fileStorage.store(
                new MockMultipartFile("file", "proof.jpg", mimeType, new byte[] {1, 2, 3}), "detail-test");
        Attachment photo = Attachment.builder().delivery(delivery).fileUrl(url).fileName("proof.jpg")
                .mimeType(mimeType).fileSize(3).uploadedBy(em.getReference(User.class, csUser.getId())).build();
        em.persist(photo);
        return photo;
    }

    private ProductionStage stage(Long id, String name) {
        return em.merge(ProductionStage.builder().id(id).stageNo(id.intValue()).name(name).build());
    }

    private void orderStage(ProductionStage stage) {
        em.persist(RxOrderStage.builder().id(new RxOrderStageId())
                .rxOrder(em.getReference(RxOrder.class, order.getId())).stage(stage)
                .setBy(em.getReference(User.class, csUser.getId())).build());
    }

    private void orderLevelService() {
        em.persist(RxOrderAdditionalService.builder().rxOrder(em.getReference(RxOrder.class, order.getId()))
                .additionalService(em.getReference(AdditionalService.class, tinting.getId()))
                .unitPrice(new BigDecimal("30000")).build());
        reload();
    }

    private ProductionJob job(OrderItem item, String jobNo, int attemptNo, boolean active, ProductionJobStatus status) {
        ProductionJob job = ProductionJob.builder().orderItem(em.getReference(OrderItem.class, item.getId()))
                .jobNo(jobNo).attemptNo(attemptNo).jobActive(active).status(status)
                .approvedBy(em.getReference(User.class, csUser.getId()))
                .approvedAt(LocalDateTime.of(2026, 12, 21, 8, 0)).build();
        em.persist(job);
        return job;
    }

    private void execution(ProductionJob job, ProductionStage stage, int seq, StageExecutionStatus status) {
        em.persist(StageExecution.builder().productionJob(job).stage(stage).seq(seq).status(status).build());
    }

    private void eyeRework(ProductionJob job, ProductionStage stage, String eye, StageExecutionStatus status) {
        em.persist(StageExecution.builder().productionJob(job).stage(stage).seq(1).eye(eye).rework(true)
                .status(status).build());
        em.flush();
    }

    private AdditionalService persistService(ServiceGroup group, String code, String name) {
        AdditionalService service = AdditionalService.builder().serviceCode(code).name(name).serviceGroup(group)
                .retailPrice(new BigDecimal("100000")).build();
        em.persist(service);
        return service;
    }

    static LensProduct persistLens(EntityManager em) {
        Brand brand = Brand.builder().name("Brand 801").build();
        LensDesign design = LensDesign.builder().name("Design 801").build();
        VisionZone zone = VisionZone.builder().name("Zone 801").build();
        RefractiveIndex index = RefractiveIndex.builder().name("1.56 T").indexValue(new BigDecimal("1.56")).build();
        LensMaterial material = LensMaterial.builder().name("Material 801").build();
        Coating coating = Coating.builder().name("Coating 801").build();
        for (Object row : new Object[] {brand, design, zone, index, material, coating}) {
            em.persist(row);
        }
        LensProduct product = LensProduct.builder().daisyCode("DC-801").nameDaisy("Lens 801").lwCode("LW-801")
                .brand(brand).lensType(em.merge(LensType.builder().id(801L).code("T801").name("Type 801").build()))
                .lensDesign(design).visionZone(zone).refractiveIndex(index).lensMaterial(material).coating(coating)
                .retailPricePair(new BigDecimal("400000")).build();
        em.persist(product);
        return product;
    }
}
