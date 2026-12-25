package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.warranty.WarrantyRequestFilter;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.warranty.impl.WarrantyRequestServiceImpl;

/**
 * Warranty request scope (GBR-CM-23 applied to UC-DE-09 / UC-CS-14): a Branch reads the requests of its branch, a Head
 * Office those of its dealer, a Sales those of the dealers currently assigned; CS, QC and Lab Leader read all. Out of
 * scope the request and its evidence answer 404 before any file is looked up. A warranty request needs a lens product,
 * so these checks run on the service with mocks instead of H2.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WarrantyDataScopeTest {

    private static final long DEALER_A = 1L;
    private static final long DEALER_B = 2L;
    private static final long BRANCH_A1 = 11L;
    private static final long BRANCH_A2 = 12L;
    private static final long REQUEST_ID = 100L;
    private static final long SALES_USER = 50L;

    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private AttachmentRepository attachmentRepository;

    @InjectMocks private WarrantyRequestServiceImpl service;

    @BeforeEach
    void salesIsAssignedToDealerAOnly() {
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(anyLong(), anyLong()))
                .thenReturn(false);
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_A, SALES_USER))
                .thenReturn(true);
        when(attachmentRepository.findByIdAndWarrantyRequestId(anyLong(), anyLong())).thenReturn(Optional.empty());
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Branch: yêu cầu của chi nhánh khác cùng đại lý: 404, không tra file")
    void branchCannotReachAnotherBranch() {
        signIn("BRANCH", 7L, DEALER_A, BRANCH_A1);
        givenRequestOf(DEALER_A, BRANCH_A2);

        expectOutOfScope();
    }

    @Test
    @DisplayName("Branch: yêu cầu của chi nhánh mình qua được kiểm phạm vi")
    void branchReachesItsOwnBranch() {
        signIn("BRANCH", 7L, DEALER_A, BRANCH_A1);
        givenRequestOf(DEALER_A, BRANCH_A1);

        expectInScope();
    }

    @Test
    @DisplayName("Head Office: yêu cầu của đại lý khác: 404; của chi nhánh bất kỳ thuộc mình: qua")
    void headOfficeReachesItsOwnDealerOnly() {
        signIn("DEALER", 8L, DEALER_A, null);
        givenRequestOf(DEALER_B, 21L);
        expectOutOfScope();

        givenRequestOf(DEALER_A, BRANCH_A2);
        expectInScope();
    }

    @Test
    @DisplayName("Sales: đại lý được giao qua, đại lý khác 404")
    void salesReachesAssignedDealersOnly() {
        signIn("SALES", SALES_USER, null, null);
        givenRequestOf(DEALER_B, 21L);
        expectOutOfScope();

        givenRequestOf(DEALER_A, BRANCH_A1);
        expectInScope();
    }

    @ParameterizedTest
    @ValueSource(strings = {"WORKER", "ACCOUNTANT", "DIRECTOR", "ADMIN"})
    @DisplayName("Role ngoài luồng bảo hành: chi tiết và bằng chứng 404")
    void otherRolesCannotReachARequest(String role) {
        signIn(role, 9L, null, null);
        givenRequestOf(DEALER_A, BRANCH_A1);

        expectOutOfScope();
    }

    @ParameterizedTest
    @ValueSource(strings = {"WORKER", "ACCOUNTANT", "DIRECTOR", "ADMIN"})
    @DisplayName("Role ngoài luồng bảo hành: danh sách lọc bằng điều kiện luôn sai (trang rỗng)")
    @SuppressWarnings("unchecked")
    void otherRolesListNothing(String role) {
        signIn(role, 9L, null, null);
        when(warrantyRequestRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        ArgumentCaptor<Specification<WarrantyRequest>> spec = ArgumentCaptor.forClass(Specification.class);
        verify(warrantyRequestRepository).findAll(spec.capture(), any(Pageable.class));
        Root<WarrantyRequest> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder builder = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        spec.getValue().toPredicate(root, query, builder);
        verify(builder).disjunction();
    }

    private void expectOutOfScope() {
        assertThatThrownBy(() -> service.viewRequest(REQUEST_ID)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.loadEvidence(REQUEST_ID, 5L)).isInstanceOf(ResourceNotFoundException.class);
        verify(attachmentRepository, never()).findByIdAndWarrantyRequestId(anyLong(), eq(REQUEST_ID));
    }

    /** Past the scope check the evidence lookup runs (and finds no file here). */
    private void expectInScope() {
        assertThatThrownBy(() -> service.loadEvidence(REQUEST_ID, 5L)).isInstanceOf(ResourceNotFoundException.class);
        verify(attachmentRepository).findByIdAndWarrantyRequestId(5L, REQUEST_ID);
    }

    private void givenRequestOf(long dealerId, long branchId) {
        Dealer dealer = new Dealer();
        dealer.setId(dealerId);
        Branch branch = new Branch();
        branch.setId(branchId);
        RxOrder order = new RxOrder();
        order.setDealer(dealer);
        order.setBranch(branch);
        OrderItem item = new OrderItem();
        item.setRxOrder(order);
        WarrantyRequest request = new WarrantyRequest();
        request.setId(REQUEST_ID);
        request.setOrderItem(item);
        org.mockito.Mockito.clearInvocations(attachmentRepository);
        when(warrantyRequestRepository.findWithDetailsById(REQUEST_ID)).thenReturn(Optional.of(request));
    }

    private static void signIn(String role, Long userId, Long dealerId, Long branchId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(userId).username("u").dealerId(dealerId).branchId(branchId)
                .authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
