package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.order.impl.RxOrderServiceImpl;

/**
 * GBR-SA-01: a priced finished lens without a blank in the current conversion table cannot be submitted, neither as a
 * new order nor when a Returned order is sent again (UC-DE-13 step 6, GBR-DE-12). A "-BH" warranty order keeps the
 * lens of the original order, so it is exempt when it is created and when it is sent again.
 * The step right after the lens checks throws {@link PastLensCheck}, so an accepted order is recognised by it.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LensWithoutBlankOrderTest {
    private static final long LENS_ID = 7L;
    private static final long DEALER_ID = 3L;
    private static final long ORDER_ID = 50L;
    private static final String NOT_AVAILABLE = "LENS_NOT_AVAILABLE";

    private static final class PastLensCheck extends RuntimeException {
    }

    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private LensProductRepository lensProductRepository;
    @Mock private LensBlankConversionRepository conversionRepository;
    @Mock private AdditionalServiceRepository additionalServiceRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    private RxOrderServiceImpl service;

    private final Dealer dealer = Dealer.builder().id(DEALER_ID).dealerCode("DLR").taxCode("0100000000")
            .status(DealerStatus.ACTIVE).defaultDiscountPct(BigDecimal.ZERO).build();

    @BeforeEach
    void setUp() {
        service = RxOrderServiceTestFactory.create(RxOrderServiceImpl.class, this);
        login("SALES");
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(anyLong(), anyLong()))
                .thenReturn(true);
        when(employeeRepository.findByUserId(anyLong())).thenReturn(Optional.of(Employee.builder().id(1L).build()));
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(additionalServiceRepository.findSelectableForLens(any(), any(), any(), eq(false)))
                .thenThrow(new PastLensCheck());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void submitRefusesALensWithoutBlankOnEveryLineAndSavesNothing() {
        lens(0);

        assertNotAvailable(() -> service.submit(submission(line(), line()), null));

        verify(rxOrderRepository, never()).save(any());
        verify(orderStatusHistoryRepository, never()).save(any());
        verifyNoInteractions(codeGeneratorService);
    }

    @Test
    void submitAcceptsALensWithBlank() {
        lens(2);

        assertPasses(() -> service.submit(submission(line(), line()), null));
    }

    @Test
    void resubmitOfAReturnedOrderRefusesALensWithoutBlankAndKeepsTheOrder() {
        lens(0);
        RxOrder order = returnedOrder(null);

        assertNotAvailable(() -> service.resubmitReturnedOrder(ORDER_ID, resubmission()));

        assertThat(order.getOrderStatus().getId()).isEqualTo(OrderStatusCode.RETURNED.getId());
        assertThat(order.getOrderCode()).isEqualTo("DLR-2612-001");
        verify(rxOrderRepository, never()).save(any());
        verify(orderStatusHistoryRepository, never()).save(any());
        verifyNoInteractions(codeGeneratorService);
    }

    @Test
    void resubmitOfAReturnedOrderAcceptsALensWithBlank() {
        lens(1);
        returnedOrder(null);

        assertPasses(() -> service.resubmitReturnedOrder(ORDER_ID, resubmission()));
    }

    @Test
    void chargeableWarrantyOrderIsCreatedWithALensWithoutBlank() {
        login("CS");
        LensProduct lens = lens(0);
        RxOrder original = RxOrder.builder().id(60L).orderCode("RX-60").dealer(dealer).build();
        OrderItem item = OrderItem.builder().id(61L).rxOrder(original).lensProduct(lens).quantity(1).build();
        item.addEye(OrderEye.builder().side(EyeSide.R).sph(BigDecimal.ZERO).cyl(BigDecimal.ZERO).build());
        when(warrantyRequestRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(WarrantyRequest.builder().id(5L)
                .orderItem(item).eye(WarrantyEye.R).processingStatus(WarrantyProcessingStatus.CHARGEABLE).build()));
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(60L)).thenReturn(Optional.of(original));

        assertPasses(() -> service.submitWarrantyOrder(5L, new CreateWarrantyOrderRequest(
                DiscountInput.PERCENT, BigDecimal.ZERO, null, false, null, false)));
    }

    @Test
    void returnedWarrantyOrderIsSentAgainWithALensWithoutBlank() {
        lens(0);
        returnedOrder(WarrantyRequest.builder().id(5L).processingStatus(WarrantyProcessingStatus.CHARGEABLE).build());

        assertPasses(() -> service.resubmitReturnedOrder(ORDER_ID, resubmission()));
    }

    private void assertPasses(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(PastLensCheck.class);
    }

    private void assertNotAvailable(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                error -> assertThat(error.getErrorCode().name()).isEqualTo(NOT_AVAILABLE));
    }

    /** An active single-vision lens with this many blanks in the current conversion table. */
    private LensProduct lens(long blankCount) {
        LensProduct lens = LensProduct.builder().id(LENS_ID)
                .lensType(LensType.builder().id(1L).code("SV").build())
                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.56")).build()).build();
        when(lensProductRepository.findByIdAndStatus(LENS_ID, LensProductStatus.ACTIVE)).thenReturn(Optional.of(lens));
        when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(blankCount);
        return lens;
    }

    private RxOrder returnedOrder(WarrantyRequest warrantyRequest) {
        RxOrder order = RxOrder.builder().id(ORDER_ID).orderCode("DLR-2612-001").dealer(dealer).version(0)
                .discountPct(BigDecimal.ZERO).warrantyRequest(warrantyRequest)
                .orderStatus(status(OrderStatusCode.RETURNED)).build();
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(rxOrderRepository.findOne(any(Specification.class))).thenReturn(Optional.of(order));
        return order;
    }

    private static ResubmitRxOrderRequest resubmission() {
        ResubmitRxOrderRequest request = new ResubmitRxOrderRequest();
        request.setVersion(0);
        request.setItems(List.of(line(), line()));
        return request;
    }

    private static SubmitRxOrderRequest submission(OrderItemRequest... lines) {
        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setDealerId(DEALER_ID);
        request.setItems(List.of(lines));
        return request;
    }

    private static OrderItemRequest line() {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(EyeSide.R);
        eye.setQuantity(1);
        eye.setSph(BigDecimal.ZERO);
        eye.setCyl(BigDecimal.ZERO);

        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(LENS_ID);
        line.setEyes(List.of(eye));
        return line;
    }

    private static OrderStatus status(OrderStatusCode code) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).build();
    }

    private static void login(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(1L).username("user").authorities(authorities).build();
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
