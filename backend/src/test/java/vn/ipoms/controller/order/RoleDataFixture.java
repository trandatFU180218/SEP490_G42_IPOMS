package vn.ipoms.controller.order;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;

/**
 * Data for the role data tests: one dealer with a Branch, its Sales, and one submitted order of the Branch with a price,
 * a discount, an end customer, an address and a pending recall. Assertions run on the JSON the API really sends;
 * {@link #absent(String)} accepts a missing key or a null value.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class RoleDataFixture {

    @Autowired protected MockMvc mvc;
    @Autowired protected UserRepository users;
    @Autowired protected EmployeeRepository employees;
    @Autowired protected DealerRepository dealers;
    @Autowired protected BranchRepository branches;
    @Autowired protected SalesAssignmentRepository assignments;
    @Autowired protected OrderStatusRepository statuses;
    @Autowired protected RxOrderRepository orders;
    @Autowired protected RecallRequestRepository recalls;

    protected User headOfficeUser;
    protected User branchUser;
    protected User salesUser;
    protected Dealer dealer;
    protected Branch branch;
    protected RxOrder order;

    @BeforeEach
    void createOrderOfTheBranch() {
        headOfficeUser = account("t-ho-801");
        branchUser = account("t-br-801");
        salesUser = account("t-sales-801");
        dealer = dealers.saveAndFlush(Dealer.builder().dealerCode("80001").codeStatus(DealerCodeStatus.VERIFIED)
                .name("Dai ly 801").taxCode("0108000001").address("A").phone("0980100000").email("d801@t.vn")
                .contactPerson("C").defaultDiscountPct(new BigDecimal("12")).creditLimit(new BigDecimal("50000000"))
                .paymentTermDays(30).status(DealerStatus.ACTIVE).headOfficeUser(headOfficeUser)
                .createdBy(headOfficeUser.getId()).build());
        branch = branches.saveAndFlush(Branch.builder().dealer(dealer).branchCode("CN01").name("Chi nhanh Cau Giay")
                .address("B").receiverName("R").phone("0980100001").user(branchUser)
                .createdBy(headOfficeUser.getId()).build());
        Employee sales = employees.saveAndFlush(Employee.builder().employeeCode("NV801").fullName("Sales 801")
                .department("SALES").user(salesUser).build());
        assignments.saveAndFlush(SalesAssignment.builder().dealer(dealer).salesEmployee(sales)
                .startAt(LocalDateTime.of(2026, 11, 1, 8, 0)).build());

        order = orders.saveAndFlush(RxOrder.builder().orderCode("80001-RX-0001").dealer(dealer).branch(branch)
                .createdBy(branchUser.getId()).orderSource(OrderSource.DEALER)
                .orderStatus(orderStatus(OrderStatusCode.RECEIVED))
                .customerName("Nguyen Van Khach").customerPhone("0912345678").contactAddress("12 Tran Duy Hung")
                .storeStaffName("NV cua hang").submittedAt(LocalDateTime.of(2026, 12, 20, 9, 0))
                .retailTotal(new BigDecimal("1000000")).discountPct(new BigDecimal("12"))
                .totalAmount(new BigDecimal("880000")).build());
        recalls.saveAndFlush(RecallRequest.builder().rxOrder(order).reason("Khach doi y").requestedBy(branchUser)
                .requestedAt(LocalDateTime.of(2026, 12, 21, 9, 0)).build());
    }


    protected ResultActions detail(UserPrincipal principal) throws Exception {
        return mvc.perform(get("/api/v1/rx-orders/" + order.getId()).with(user(principal)));
    }

    protected void markHeldForCredit() {
        order.setHoldCredit(true);
        orders.saveAndFlush(order);
    }

    /** The JSON has no value at the path: the key is missing or null. */
    protected static ResultMatcher absent(String path) {
        return result -> {
            String body = result.getResponse().getContentAsString();
            try {
                Object value = JsonPath.read(body, path);
                if (value != null) {
                    throw new AssertionError("Expected no value at " + path + " but was: " + value);
                }
            } catch (PathNotFoundException missing) {
                // absent: expected
            }
        };
    }

    private OrderStatus orderStatus(OrderStatusCode code) {
        return statuses.findByCode(code.name()).orElseGet(() ->
                statuses.saveAndFlush(OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name())
                        .build()));
    }

    private User account(String name) {
        return users.saveAndFlush(User.builder().username(name).passwordHash("x").status(UserAccountStatus.ACTIVE)
                .build());
    }

    protected UserPrincipal headOffice() {
        return principal(headOfficeUser.getId(), dealer.getId(), null, "DEALER",
                "DEALER_COMMERCIAL_VIEW", "DEALER_FINANCE_VIEW", "PAYMENT_VIEW");
    }

    protected UserPrincipal branchAccount() {
        return principal(branchUser.getId(), dealer.getId(), branch.getId(), "BRANCH");
    }

    protected static UserPrincipal staff(String role) {
        return principal(1L, null, null, role);
    }

    protected static UserPrincipal principal(Long id, Long dealerId, Long branchId, String role, String... permissions) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        for (String permission : permissions) {
            authorities.add(new SimpleGrantedAuthority(permission));
        }
        return UserPrincipal.builder().id(id).username("user-" + role).dealerId(dealerId).branchId(branchId)
                .enabled(true).authorities(authorities).build();
    }
}
