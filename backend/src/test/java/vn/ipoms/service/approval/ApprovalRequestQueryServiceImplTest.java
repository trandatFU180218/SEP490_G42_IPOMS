package vn.ipoms.service.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.dto.response.approval.ApprovalRequestListItemResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;

/**
 * UC-SL-02 "Requests" tab / UC-SL-15: the Sales sees the three discount request types of an assigned dealer.
 * DR-25: "New dealer terms" and "Dealer discount change" point at the dealer, "Order discount" only at the order,
 * so the dealer of an order discount request is found through its order. Runs on H2 because the filter is a JPA query.
 * The UTC ids match sheet "ApprovalRequestQueryServiceImpl" of Report 5.1.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ApprovalRequestQueryServiceImplTest {
    @Autowired ApprovalRequestQueryService service;
    @Autowired UserRepository users;
    @Autowired EmployeeRepository employees;
    @Autowired DealerRepository dealers;
    @Autowired SalesAssignmentRepository assignments;
    @Autowired OrderStatusRepository statuses;
    @Autowired RxOrderRepository orders;
    @Autowired ApprovalRequestRepository approvals;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    private User salesUser;
    private Dealer assigned;
    private Dealer other;
    private OrderStatus held;

    @BeforeEach
    void setUp() {
        salesUser = user("t-sales-901");
        Employee sales = employees.saveAndFlush(Employee.builder().employeeCode("NV901").fullName("Sales 901")
                .department("SALES").user(salesUser).build());
        assigned = dealer("90001");
        other = dealer("90002");
        assignments.saveAndFlush(SalesAssignment.builder().dealer(assigned).salesEmployee(sales)
                .startAt(LocalDateTime.of(2026, 11, 1, 8, 0)).build());
        held = statuses.findByCode("ON_HOLD").orElseGet(() ->
                statuses.saveAndFlush(OrderStatus.builder().id(904L).code("ON_HOLD").name("On hold").build()));

        signIn("SALES");
    }

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    @DisplayName("UTC001 getDealerDiscountRequests: the three discount types of the dealer")
    void listsAllThreeDiscountTypesOfTheAssignedDealer() {
        request("AP-901", ApprovalRequestType.NEW_DEALER_TERMS, assigned, null);
        request("AP-902", ApprovalRequestType.DEALER_DISCOUNT, assigned, null);
        request("AP-903", ApprovalRequestType.ORDER_DISCOUNT, null, order(assigned, "RX-901"));

        var page = service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(0, 20));

        assertThat(page.content()).extracting(ApprovalRequestListItemResponse::type)
                .containsExactlyInAnyOrder(ApprovalRequestType.NEW_DEALER_TERMS,
                        ApprovalRequestType.DEALER_DISCOUNT, ApprovalRequestType.ORDER_DISCOUNT);
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("UTC002 getDealerDiscountRequests: requests of another dealer are left out")
    void leavesOutTheRequestsOfAnotherDealer() {
        request("AP-911", ApprovalRequestType.DEALER_DISCOUNT, assigned, null);
        request("AP-912", ApprovalRequestType.DEALER_DISCOUNT, other, null);
        request("AP-913", ApprovalRequestType.ORDER_DISCOUNT, null, order(other, "RX-913"));

        var page = service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(0, 20));

        assertThat(page.content()).extracting(ApprovalRequestListItemResponse::requestCode)
                .containsExactly("AP-911");
    }

    @Test
    @DisplayName("UTC003 getDealerDiscountRequests: warranty price requests are left out")
    void leavesOutWarrantyPriceRequests() {
        request("AP-921", ApprovalRequestType.DEALER_DISCOUNT, assigned, null);
        request("AP-922", ApprovalRequestType.WARRANTY_PRICE, assigned, null);

        var page = service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(0, 20));

        assertThat(page.content()).extracting(ApprovalRequestListItemResponse::requestCode)
                .containsExactly("AP-921");
    }

    @Test
    @DisplayName("UTC004 getDealerDiscountRequests: newest first, the requested sort is ignored")
    void sortsNewestFirst() {
        requestAt("AP-931", LocalDateTime.of(2026, 12, 12, 9, 0));
        requestAt("AP-932", LocalDateTime.of(2026, 12, 10, 9, 0));
        requestAt("AP-933", LocalDateTime.of(2026, 12, 12, 9, 0));

        var page = service.getDealerDiscountRequests(assigned.getId(),
                PageRequest.of(0, 20, Sort.by("requestCode")));

        assertThat(page.content()).extracting(ApprovalRequestListItemResponse::requestCode)
                .containsExactly("AP-933", "AP-931", "AP-932");
        var newest = page.content().get(0);
        assertThat(newest.requestedDiscount()).isEqualByComparingTo("70");
        assertThat(newest.status()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(newest.requestedAt()).isEqualTo(LocalDateTime.of(2026, 12, 12, 9, 0));
    }

    @Test
    @DisplayName("UTC005 getDealerDiscountRequests: last page")
    void returnsTheLastPage() {
        requestAt("AP-941", LocalDateTime.of(2026, 12, 10, 9, 0));
        requestAt("AP-942", LocalDateTime.of(2026, 12, 11, 9, 0));
        requestAt("AP-943", LocalDateTime.of(2026, 12, 12, 9, 0));

        var page = service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(1, 2));

        assertThat(page.content()).extracting(ApprovalRequestListItemResponse::requestCode)
                .containsExactly("AP-941");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.last()).isTrue();
    }

    @Test
    @DisplayName("UTC006 getDealerDiscountRequests: dealer without requests")
    void returnsAnEmptyPage() {
        var page = service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(0, 20));

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.last()).isTrue();
    }

    /** GBR-SL-01 / GBR-SL-33: a dealer not assigned to the Sales is answered as if it did not exist. */
    @Test
    @DisplayName("UTC007 getDealerDiscountRequests: dealer not assigned to the Sales")
    void refusesADealerNotAssignedToTheSales() {
        assertThatThrownBy(() -> service.getDealerDiscountRequests(other.getId(), PageRequest.of(0, 20)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC008 getDealerDiscountRequests: user is not a Sales")
    void refusesAnotherRole() {
        signIn("ACCOUNTANT");

        assertThatThrownBy(() -> service.getDealerDiscountRequests(assigned.getId(), PageRequest.of(0, 20)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
    }

    private void signIn(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(salesUser.getId()).username(salesUser.getUsername())
                .authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private User user(String name) {
        return users.saveAndFlush(User.builder().username(name).passwordHash("x")
                .status(UserAccountStatus.ACTIVE).build());
    }

    private Dealer dealer(String code) {
        User owner = user("t-owner-" + code);
        return dealers.saveAndFlush(Dealer.builder().dealerCode(code).codeStatus(DealerCodeStatus.VERIFIED)
                .name("D " + code).address("A").phone("09" + code + "000").email("d" + code + "@t.vn")
                .contactPerson("C").defaultDiscountPct(BigDecimal.TEN).creditLimit(BigDecimal.valueOf(5_000_000))
                .status(DealerStatus.ACTIVE).headOfficeUser(owner).createdBy(owner.getId()).build());
    }

    private RxOrder order(Dealer dealer, String code) {
        return orders.saveAndFlush(RxOrder.builder().orderCode(code).dealer(dealer).createdBy(salesUser.getId())
                .orderSource(OrderSource.SALES).orderStatus(held).holdDiscount(true)
                .discountPct(BigDecimal.valueOf(70)).build());
    }

    private void request(String code, ApprovalRequestType type, Dealer dealer, RxOrder order) {
        approvals.saveAndFlush(ApprovalRequest.builder().requestCode(code).requestType(type).dealer(dealer)
                .rxOrder(order).requestedValue(BigDecimal.valueOf(70)).permittedValue(BigDecimal.valueOf(65))
                .reason("Reason").requestedBy(salesUser).build());
    }

    /** requested_at is set by Hibernate on insert, so the test value is written afterwards. */
    private void requestAt(String code, LocalDateTime requestedAt) {
        request(code, ApprovalRequestType.DEALER_DISCOUNT, assigned, null);
        jdbc.update("update approval_request set requested_at = ? where request_code = ?", requestedAt, code);
        entityManager.clear();
    }
}
