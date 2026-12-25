package vn.ipoms.controller.scope;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;

/**
 * Two dealers for the data scope tests (GBR-CM-23, GBR-DE-04): dealer A with branches A1 and A2, dealer B with branch
 * B1. Sales S is assigned to A; Sales T was assigned to A, the assignment ended, and is now assigned to B. One
 * submitted order per branch, one photo on the orders of A1 and B1, one payment request per dealer. The signed-in
 * accounts carry the permissions of the seed (init-db 02, 18).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class DataScopeFixture {

    protected static final String[] DEALER_PERMISSIONS = {
        "DEALER_COMMERCIAL_VIEW", "DEALER_FINANCE_VIEW", "PAYMENT_VIEW", "CATALOG_VIEW_INTERNAL"};
    protected static final String[] BRANCH_PERMISSIONS = {"CATALOG_VIEW_INTERNAL"};
    protected static final String[] SALES_PERMISSIONS = {
        "DEALER_COMMERCIAL_VIEW", "DEALER_FINANCE_VIEW", "PAYMENT_VIEW", "CATALOG_VIEW_INTERNAL",
        "CREDIT_REQUEST_VIEW"};

    @Autowired protected MockMvc mvc;
    @Autowired protected UserRepository users;
    @Autowired protected EmployeeRepository employees;
    @Autowired protected DealerRepository dealers;
    @Autowired protected BranchRepository branches;
    @Autowired protected SalesAssignmentRepository assignments;
    @Autowired protected OrderStatusRepository statuses;
    @Autowired protected RxOrderRepository orders;
    @Autowired protected PaymentRequestRepository payments;
    @Autowired protected AttachmentRepository attachments;
    @Autowired protected FileStorageService fileStorage;

    protected Dealer dealerA;
    protected Dealer dealerB;
    protected Branch branchA1;
    protected Branch branchA2;
    protected Branch branchB1;
    protected User headOfficeA;
    protected User branchUserA1;
    protected User salesS;
    protected User salesT;
    protected RxOrder orderA1;
    protected RxOrder orderA2;
    protected RxOrder orderB1;
    protected Attachment photoA1;
    protected Attachment photoB1;
    protected PaymentRequest paymentA;
    protected PaymentRequest paymentB;

    @BeforeEach
    void createTwoDealers() {
        headOfficeA = account("t-scope-ho-a");
        User headOfficeB = account("t-scope-ho-b");
        branchUserA1 = account("t-scope-br-a1");
        dealerA = dealer("70001", headOfficeA);
        dealerB = dealer("70002", headOfficeB);
        branchA1 = branch(dealerA, "CN01", branchUserA1);
        branchA2 = branch(dealerA, "CN02", account("t-scope-br-a2"));
        branchB1 = branch(dealerB, "CN01", account("t-scope-br-b1"));

        salesS = account("t-scope-sales-s");
        salesT = account("t-scope-sales-t");
        Employee employeeS = employee("NV701", salesS);
        Employee employeeT = employee("NV702", salesT);
        assign(dealerA, employeeS, null);
        assign(dealerA, employeeT, LocalDateTime.of(2026, 11, 30, 17, 0));
        assign(dealerB, employeeT, null);

        orderA1 = order(dealerA, branchA1, "70001-RX-0001");
        orderA2 = order(dealerA, branchA2, "70001-RX-0002");
        orderB1 = order(dealerB, branchB1, "70002-RX-0001");
        photoA1 = photo(orderA1);
        photoB1 = photo(orderB1);
        paymentA = payment(dealerA, "PR-70001");
        paymentB = payment(dealerB, "PR-70002");
    }

    protected UserPrincipal headOfficeOfA() {
        return principal(headOfficeA.getId(), dealerA.getId(), null, "DEALER", DEALER_PERMISSIONS);
    }

    protected UserPrincipal branchA1Account() {
        return principal(branchUserA1.getId(), dealerA.getId(), branchA1.getId(), "BRANCH", BRANCH_PERMISSIONS);
    }

    protected UserPrincipal salesOfA() {
        return principal(salesS.getId(), null, null, "SALES", SALES_PERMISSIONS);
    }

    /** Assigned to dealer B now; the assignment to dealer A has ended. */
    protected UserPrincipal salesWhoLeftA() {
        return principal(salesT.getId(), null, null, "SALES", SALES_PERMISSIONS);
    }

    protected static UserPrincipal principal(Long id, Long dealerId, Long branchId, String role,
                                             String... permissions) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        for (String permission : permissions) {
            authorities.add(new SimpleGrantedAuthority(permission));
        }
        return UserPrincipal.builder().id(id).username("user-" + role).dealerId(dealerId).branchId(branchId)
                .enabled(true).authorities(authorities).build();
    }

    private User account(String name) {
        return users.saveAndFlush(User.builder().username(name).passwordHash("x").status(UserAccountStatus.ACTIVE)
                .build());
    }

    private Dealer dealer(String code, User owner) {
        return dealers.saveAndFlush(Dealer.builder().dealerCode(code).codeStatus(DealerCodeStatus.VERIFIED)
                .name("Dai ly " + code).taxCode("01" + code + "001").address("A").phone("09" + code + "000")
                .email("d" + code + "@t.vn").contactPerson("C").defaultDiscountPct(BigDecimal.TEN)
                .creditLimit(new BigDecimal("50000000")).status(DealerStatus.ACTIVE).headOfficeUser(owner)
                .createdBy(owner.getId()).build());
    }

    private Branch branch(Dealer dealer, String code, User user) {
        return branches.saveAndFlush(Branch.builder().dealer(dealer).branchCode(code)
                .name("Chi nhanh " + dealer.getDealerCode() + "-" + code).address("B").receiverName("R")
                .phone("09" + dealer.getDealerCode() + code.substring(2)).user(user).createdBy(dealer.getCreatedBy())
                .build());
    }

    private Employee employee(String code, User user) {
        return employees.saveAndFlush(Employee.builder().employeeCode(code).fullName("Sales " + code)
                .department("SALES").user(user).build());
    }

    private void assign(Dealer dealer, Employee sales, LocalDateTime endAt) {
        assignments.saveAndFlush(SalesAssignment.builder().dealer(dealer).salesEmployee(sales)
                .startAt(LocalDateTime.of(2026, 11, 1, 8, 0)).endAt(endAt).build());
    }

    private RxOrder order(Dealer dealer, Branch branch, String code) {
        return orders.saveAndFlush(RxOrder.builder().orderCode(code).dealer(dealer).branch(branch)
                .createdBy(branch.getUser().getId()).orderSource(OrderSource.DEALER)
                .orderStatus(orderStatus(OrderStatusCode.RECEIVED)).customerName("Khach " + code)
                .submittedAt(LocalDateTime.of(2026, 12, 20, 9, 0)).retailTotal(new BigDecimal("1000000"))
                .totalAmount(new BigDecimal("900000")).build());
    }

    private Attachment photo(RxOrder order) {
        MockMultipartFile file = new MockMultipartFile("photos", order.getOrderCode() + ".png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G'});
        String url = fileStorage.store(file, "scope-test");
        return attachments.saveAndFlush(Attachment.builder().rxOrder(order).fileUrl(url)
                .fileName(file.getOriginalFilename()).mimeType("image/png").fileSize((int) file.getSize())
                .uploadedBy(users.getReferenceById(order.getCreatedBy())).uploadedAt(LocalDateTime.now()).build());
    }

    private PaymentRequest payment(Dealer dealer, String code) {
        return payments.saveAndFlush(PaymentRequest.builder().requestCode(code).dealer(dealer)
                .requestAmount(new BigDecimal("500000")).transferContent(code).debtAtCreation(BigDecimal.ZERO)
                .createdBy(salesS.getId()).createdAt(LocalDateTime.of(2026, 12, 21, 9, 0)).build());
    }

    private OrderStatus orderStatus(OrderStatusCode code) {
        return statuses.findByCode(code.name()).orElseGet(() ->
                statuses.saveAndFlush(OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name())
                        .build()));
    }
}
