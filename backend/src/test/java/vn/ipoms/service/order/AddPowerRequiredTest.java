package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.impl.RxOrderServiceImpl;

/**
 * ADD > 0 on every ordered eye of a bifocal / progressive lens, at submission and resubmission; a "-BH" order is exempt.
 * The step right after the check throws {@link PastAddCheck}, so an accepted prescription is recognised by it.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AddPowerRequiredTest {
    private static final long LENS_ID = 7L;
    private static final long DEALER_ID = 3L;

    private static final class PastAddCheck extends RuntimeException {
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
    private RxOrderServiceImpl service;

    private final Dealer dealer = Dealer.builder().id(DEALER_ID).taxCode("0100000000").status(DealerStatus.ACTIVE)
            .defaultDiscountPct(BigDecimal.ZERO).build();

    @BeforeEach
    void setUp() {
        service = RxOrderServiceTestFactory.create(RxOrderServiceImpl.class, this);
        login("SALES");
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(anyLong(), anyLong()))
                .thenReturn(true);
        when(employeeRepository.findByUserId(anyLong())).thenReturn(Optional.of(Employee.builder().id(1L).build()));
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(additionalServiceRepository.findSelectableForLens(any(), any(), any(), eq(false)))
                .thenThrow(new PastAddCheck());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void submitRefusesEveryOrderedEyeWithoutAdd() {
        for (String type : List.of("BF", "PAL")) {
            lens(type);
            assertAddErrors(() -> service.submit(submission(eye(EyeSide.R, 1, null), eye(EyeSide.L, 1, "0")), null),
                    "items[0].eyes[0].addPower", "items[0].eyes[1].addPower");
        }
    }

    @Test
    void submitAcceptsAddOnTheOrderedEyesOnly() {
        lens("PAL");
        assertPasses(() -> service.submit(submission(eye(EyeSide.R, 1, "2.00"), eye(EyeSide.L, 0, null)), null));
    }

    @Test
    void singleVisionNeedsNoAdd() {
        lens("SV");
        assertPasses(() -> service.submit(submission(eye(EyeSide.R, 1, null), eye(EyeSide.L, 1, null)), null));
    }

    @Test
    void resubmitRefusesAMissingAdd() {
        lens("PAL");
        RxOrder order = RxOrder.builder().id(50L).dealer(dealer).version(0)
                .orderStatus(status(OrderStatusCode.RETURNED)).build();
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(50L)).thenReturn(Optional.of(order));
        when(rxOrderRepository.findOne(any(Specification.class))).thenReturn(Optional.of(order));
        ResubmitRxOrderRequest request = new ResubmitRxOrderRequest();
        request.setVersion(0);
        request.setItems(List.of(line(eye(EyeSide.R, 1, null))));

        assertAddErrors(() -> service.resubmitReturnedOrder(50L, request), "items[0].eyes[0].addPower");
    }

    @Test
    void warrantyOrderCopiedFromAnOldOrderWithoutAddIsNotBlocked() {
        login("CS");
        LensProduct lens = lens("PAL");
        RxOrder original = RxOrder.builder().id(60L).orderCode("RX-60").dealer(dealer).build();
        OrderItem item = OrderItem.builder().id(61L).rxOrder(original).lensProduct(lens).quantity(1).build();
        item.addEye(OrderEye.builder().side(EyeSide.R).sph(BigDecimal.ZERO).cyl(BigDecimal.ZERO).build());
        when(warrantyRequestRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(WarrantyRequest.builder().id(5L)
                .orderItem(item).eye(WarrantyEye.R).processingStatus(WarrantyProcessingStatus.CHARGEABLE).build()));
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(60L)).thenReturn(Optional.of(original));

        assertPasses(() -> service.submitWarrantyOrder(5L, new CreateWarrantyOrderRequest(
                DiscountInput.PERCENT, BigDecimal.ZERO, null, false, null, false)));
    }

    private void assertPasses(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(PastAddCheck.class);
    }

    private void assertAddErrors(ThrowingCallable call, String... fields) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, error -> {
            assertThat(error.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
            assertThat(error.getFieldErrors()).extracting(ErrorResponse.FieldViolation::field).containsExactly(fields);
        });
    }

    private LensProduct lens(String typeCode) {
        LensProduct lens = LensProduct.builder().id(LENS_ID)
                .lensType(LensType.builder().id(1L).code(typeCode).build())
                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.56")).build()).build();
        when(lensProductRepository.findByIdAndStatus(LENS_ID, LensProductStatus.ACTIVE)).thenReturn(Optional.of(lens));
        when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(1L);
        return lens;
    }

    private static SubmitRxOrderRequest submission(OrderEyeRequest... eyes) {
        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setDealerId(DEALER_ID);
        request.setItems(List.of(line(eyes)));
        return request;
    }

    private static OrderItemRequest line(OrderEyeRequest... eyes) {
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(LENS_ID);
        line.setEyes(List.of(eyes));
        return line;
    }

    private static OrderEyeRequest eye(EyeSide side, int quantity, String add) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(side);
        eye.setQuantity(quantity);
        eye.setSph(BigDecimal.ZERO);
        eye.setCyl(BigDecimal.ZERO);
        eye.setAddPower(add == null ? null : new BigDecimal(add));
        return eye;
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
