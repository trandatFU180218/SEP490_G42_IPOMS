package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.Lens;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.ServiceGroup;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.EmployeeHasDealer;
import vn.ipoms.entity.dealer.EmployeeHasDealerId;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RequestTypeCode;
import vn.ipoms.entity.finance.DealerCredit;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.finance.DealerCreditRepository;
import vn.ipoms.repository.order.RequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;

/** Runs UC-DE-01 against the real services on H2; each test builds its own dealer and lens. */
@SpringBootTest
@ActiveProfiles("test")
class RxOrderServiceIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(1000);

    @Autowired private RxOrderService rxOrderService;
    @Autowired private RxOrderRepository rxOrderRepository;
    @Autowired private RequestRepository requestRepository;
    @Autowired private DealerCreditRepository dealerCreditRepository;
    @Autowired private TransactionTemplate tx;
    @Autowired private EntityManager em;

    private Dealer dealer;
    private DealerCredit credit;
    private Lens lens;
    private User dealerUser;
    private User salesUser;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> {
            long n = SEQ.incrementAndGet();
            dealer = persist(Dealer.builder().dealerCode("D" + n).dealerName("Dealer " + n)
                    .codeTax("TAX" + n).status("ACTIVE").address("HN").createdBy(1L).build());
            credit = persist(DealerCredit.builder().dealer(dealer).creditLimit(BigDecimal.valueOf(10_000_000))
                    .availableAmount(BigDecimal.valueOf(10_000_000)).build());
            lens = persist(newLens(n));
            dealerUser = persist(User.builder().userName("dealer" + n).hashPassword("x")
                    .fullName("Dealer user").dealer(dealer).build());
            Employee sales = persist(Employee.builder().employeeCode("E" + n).fullName("Sales")
                    .department("SALES").salesCode("S" + n).build());
            salesUser = persist(User.builder().userName("sales" + n).hashPassword("x")
                    .fullName("Sales user").employee(sales).build());
            persist(EmployeeHasDealer.builder().id(new EmployeeHasDealerId(sales.getId(), dealer.getId()))
                    .employee(sales).dealer(dealer).startTime(LocalDateTime.now()).build());
        });
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void dealerSubmit_withinLimit_becomesPendingAndDeductsCredit() {
        loginDealer();
        RxOrderResponse draft = rxOrderService.createDraft(order(1, 1));
        assertThat(draft.getStatusId()).isEqualTo(OrderStatusCode.DRAFT.getId());
        assertThat(draft.getOrderCode()).isNull();
        assertThat(draft.getRetailTotal()).isEqualByComparingTo("1000000");
        assertThat(draft.getTotal()).isNull();

        RxOrderResponse submitted = rxOrderService.submit(draft.getId(), new SubmitRxOrderRequest());

        assertThat(submitted.getStatusId()).isEqualTo(OrderStatusCode.PENDING.getId());
        // Seq is shared by the whole factory and other tests also submit orders, so it is not always 001.
        assertThat(submitted.getOrderCode()).matches(dealer.getDealerCode() + "-\\d{4}-\\d{3}");
        assertThat(submitted.isHoldDiscount()).isFalse();
        assertThat(submitted.isHoldCredit()).isFalse();
        assertThat(usedCredit()).isEqualByComparingTo("1000000");
    }

    @Test
    void pricing_pairsThenSingles() {
        loginDealer();
        // R=2, L=1: 1 pair (1,000,000) + 1 single (600,000)
        assertThat(rxOrderService.createDraft(order(2, 1)).getRetailTotal()).isEqualByComparingTo("1600000");
    }

    @Test
    void salesDiscountAbove65_needsReasonThenHoldsForDiscount() {
        loginSales();
        SaveRxOrderRequest request = order(1, 1);
        request.setDealerId(dealer.getId());
        request.setDiscountPercent(BigDecimal.valueOf(70));
        Long id = rxOrderService.createDraft(request).getId();

        assertError(() -> rxOrderService.submit(id, new SubmitRxOrderRequest()),
                ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
        assertThat(usedCredit()).isEqualByComparingTo("0");

        SubmitRxOrderRequest submit = new SubmitRxOrderRequest();
        submit.setDiscountApprovalReason("Big customer");
        RxOrderResponse submitted = rxOrderService.submit(id, submit);

        assertThat(submitted.getStatusId()).isEqualTo(OrderStatusCode.PENDING.getId());
        assertThat(submitted.isHoldDiscount()).isTrue();
        assertThat(submitted.isHoldCredit()).isFalse();
        assertThat(submitted.getOrderCode()).contains("-S");
        assertThat(submitted.getTotal()).isEqualByComparingTo("300000");
        assertThat(usedCredit()).isEqualByComparingTo("300000");
        assertThat(requestTypesOf(id)).containsExactly(RequestTypeCode.DISCOUNT_APPROVAL.getId());
    }

    @Test
    void overCredit_needsConfirmationThenHoldsForCredit() {
        loginDealer();
        tx.executeWithoutResult(status -> {
            DealerCredit row = em.find(DealerCredit.class, credit.getId());
            row.setCreditLimit(BigDecimal.valueOf(500_000));
        });
        Long id = rxOrderService.createDraft(order(1, 1)).getId();

        assertError(() -> rxOrderService.submit(id, new SubmitRxOrderRequest()),
                ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
        assertThat(usedCredit()).isEqualByComparingTo("0");
        assertThat(statusOf(id)).isEqualTo(OrderStatusCode.DRAFT.getId());

        SubmitRxOrderRequest submit = new SubmitRxOrderRequest();
        submit.setCreditApprovalConfirmed(true);
        RxOrderResponse submitted = rxOrderService.submit(id, submit);
        assertThat(submitted.getStatusId()).isEqualTo(OrderStatusCode.PENDING.getId());
        assertThat(submitted.isHoldCredit()).isTrue();
        assertThat(submitted.isHoldDiscount()).isFalse();
        assertThat(usedCredit()).isEqualByComparingTo("1000000");
        assertThat(requestTypesOf(id)).containsExactly(RequestTypeCode.CREDIT_APPROVAL.getId());
    }

    @Test
    void salesDiscountAbove65AndOverCredit_holdsForBothWithTwoRequests() {
        loginSales();
        tx.executeWithoutResult(status -> {
            DealerCredit row = em.find(DealerCredit.class, credit.getId());
            row.setCreditLimit(BigDecimal.valueOf(200_000));
        });
        SaveRxOrderRequest request = order(1, 1);
        request.setDealerId(dealer.getId());
        request.setDiscountPercent(BigDecimal.valueOf(70));
        Long id = rxOrderService.createDraft(request).getId();

        // The credit check runs on the total after discount (300,000), even with the discount on hold.
        SubmitRxOrderRequest submit = new SubmitRxOrderRequest();
        submit.setDiscountApprovalReason("Big customer");
        assertError(() -> rxOrderService.submit(id, submit), ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
        assertThat(requestTypesOf(id)).isEmpty();

        submit.setCreditApprovalConfirmed(true);
        RxOrderResponse submitted = rxOrderService.submit(id, submit);

        assertThat(submitted.getStatusId()).isEqualTo(OrderStatusCode.PENDING.getId());
        assertThat(submitted.isHoldDiscount()).isTrue();
        assertThat(submitted.isHoldCredit()).isTrue();
        assertThat(usedCredit()).isEqualByComparingTo("300000");
        assertThat(requestTypesOf(id)).containsExactlyInAnyOrder(
                RequestTypeCode.DISCOUNT_APPROVAL.getId(), RequestTypeCode.CREDIT_APPROVAL.getId());
    }

    @Test
    void orderCode_sequenceIncreasesWithEachSubmission() {
        loginDealer();
        Long first = rxOrderService.createDraft(order(1, 1)).getId();
        Long second = rxOrderService.createDraft(order(1, 1)).getId();

        String firstCode = rxOrderService.submit(first, new SubmitRxOrderRequest()).getOrderCode();
        String secondCode = rxOrderService.submit(second, new SubmitRxOrderRequest()).getOrderCode();

        assertThat(sequenceOf(secondCode)).isEqualTo(sequenceOf(firstCode) + 1);
    }

    @Test
    void nearCreditLimit_warnsWithMsg33() {
        loginDealer();
        tx.executeWithoutResult(status -> {
            DealerCredit row = em.find(DealerCredit.class, credit.getId());
            row.setCreditLimit(BigDecimal.valueOf(1_100_000));
        });
        Long id = rxOrderService.createDraft(order(1, 1)).getId();

        RxOrderResponse submitted = rxOrderService.submit(id, new SubmitRxOrderRequest());

        assertThat(submitted.getStatusId()).isEqualTo(OrderStatusCode.PENDING.getId());
        assertThat(submitted.getWarningCodes()).contains("MSG33");
    }

    @Test
    void salesCannotOrderForUnassignedDealer() {
        loginSales();
        SaveRxOrderRequest request = order(1, 1);
        request.setDealerId(dealer.getId());
        tx.executeWithoutResult(status -> em.createQuery("update EmployeeHasDealer e set e.endTime = current_timestamp"
                + " where e.dealer.id = :id").setParameter("id", dealer.getId()).executeUpdate());

        assertError(() -> rxOrderService.createDraft(request), ErrorCode.FORBIDDEN);
    }

    @Test
    void updateDraft_keepsSelectedServiceAndRejectsOtherUsers() {
        AdditionalService service = tx.execute(status -> newService("SV" + SEQ.incrementAndGet()));
        loginDealer();
        SaveRxOrderRequest request = order(1, 1);
        request.setAdditionalServiceIds(List.of(service.getId()));
        Long id = rxOrderService.createDraft(request).getId();

        RxOrderResponse updated = rxOrderService.updateDraft(id, request);
        assertThat(updated.getAdditionalServices()).hasSize(1);
        assertThat(updated.getItems()).hasSize(1);
        assertThat(updated.getRetailTotal()).isEqualByComparingTo("1100000");

        loginSales();
        assertError(() -> rxOrderService.updateDraft(id, request), ErrorCode.FORBIDDEN);
    }

    @Test
    void overTechnicalLimit_warnsAndAddsOverSpecService() {
        tx.executeWithoutResult(status -> {
            if (em.createQuery("select count(s) from AdditionalService s where s.serviceCode = '015027'", Long.class)
                    .getSingleResult() == 0) {
                newService("015027");
            }
            Lens managed = em.find(Lens.class, lens.getId());
            persist(TechnicalLimit.builder().refractiveIndex(managed.getRefractiveIndex())
                    .lensType(managed.getLensType()).sphMin(BigDecimal.valueOf(-6)).sphMax(BigDecimal.valueOf(6))
                    .cylMin(BigDecimal.valueOf(-2)).cylMax(BigDecimal.ZERO).mcomp(BigDecimal.valueOf(8)).build());
        });
        loginDealer();
        SaveRxOrderRequest request = order(1, 1);
        request.getItems().get(0).getEyes().get(0).setSph(-8.0);

        RxOrderResponse draft = rxOrderService.createDraft(request);

        assertThat(draft.getWarningCodes()).contains("MSG06");
        assertThat(draft.getAdditionalServices()).hasSize(1);
        assertThat(draft.getNote()).contains("Quá giới hạn sản xuất");
    }

    @Test
    void invalidRx_cannotBeSubmitted() {
        loginDealer();
        SaveRxOrderRequest request = order(1, 1);
        request.getItems().get(0).getEyes().get(0).setCyl(-1.25);
        Long id = rxOrderService.createDraft(request).getId();

        assertThatThrownBy(() -> rxOrderService.submit(id, new SubmitRxOrderRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("MSG07");
        assertThat(statusOf(id)).isEqualTo(OrderStatusCode.DRAFT.getId());
    }

    private void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private int sequenceOf(String orderCode) {
        return Integer.parseInt(orderCode.substring(orderCode.lastIndexOf('-') + 1));
    }

    private BigDecimal usedCredit() {
        return dealerCreditRepository.findById(credit.getId()).orElseThrow().getUsedAmount();
    }

    private Long statusOf(Long orderId) {
        return rxOrderRepository.findById(orderId).orElseThrow().getOrderStatus().getId();
    }

    private List<Long> requestTypesOf(Long orderId) {
        return requestRepository.findAll().stream()
                .filter(r -> r.getRxOrder().getId().equals(orderId))
                .map(r -> r.getRequestType().getId())
                .toList();
    }

    private SaveRxOrderRequest order(int right, int left) {
        OrderItemRequest item = new OrderItemRequest();
        item.setLensId(lens.getId());
        item.setEyes(List.of(eye("R", right), eye("L", left)));
        SaveRxOrderRequest request = new SaveRxOrderRequest();
        request.setCustomerName("Customer");
        request.setStoreStaffName("Staff");
        request.setItems(List.of(item));
        return request;
    }

    private OrderEyeRequest eye(String side, int quantity) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(side);
        eye.setSph(-1.25);
        eye.setPdFar(31.0);
        eye.setQuantity(quantity);
        return eye;
    }

    private void loginDealer() {
        login(dealerUser.getId(), dealer.getId(), "DEALER");
    }

    private void loginSales() {
        login(salesUser.getId(), null, "SALES");
    }

    private void login(Long userId, Long dealerId, String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        UserPrincipal principal = UserPrincipal.builder().id(userId).username("u" + userId).password("x")
                .dealerId(dealerId).enabled(true).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private Lens newLens(long n) {
        return Lens.builder().nameDaisy("Lens " + n).nameLw("LW " + n)
                .coating(persist(Coating.builder().id(n).nameCoating("C" + n).build()))
                .lensType(persist(LensType.builder().id(n).nameType("T" + n).build()))
                .lensDesign(persist(LensDesign.builder().id(n).nameDesign("D" + n).build()))
                .refractiveIndex(persist(RefractiveIndex.builder().id(n).indexValue((double) n).build()))
                .lensMaterial(persist(LensMaterial.builder().id(n).nameMaterial("M" + n).build()))
                .unitPricePair(BigDecimal.valueOf(1_000_000))
                .unitPriceSingle(BigDecimal.valueOf(600_000))
                .build();
    }

    private AdditionalService newService(String code) {
        long n = SEQ.incrementAndGet();
        ServiceGroup group = persist(ServiceGroup.builder().id(n).groupName("G" + n).build());
        return persist(AdditionalService.builder().serviceCode(code).serviceName("Service " + code)
                .retailPrice(BigDecimal.valueOf(100_000)).wholesalePrice(BigDecimal.valueOf(50_000))
                .serviceGroup(group).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
