package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;

/** UC-DE-01: lens, technical limit, services and totals of an order at submission. Only repositories are mocked. */
class RxOrderPricingCalculatorTest {

    private static final long LENS_ID = 7L;
    private static final long PAIR_SERVICE_ID = 11L;
    private static final long PIECE_SERVICE_ID = 12L;
    private static final String OVER_LIMIT_NOTE = "Quá giới hạn sản xuất, đề nghị xưởng xem xét để phản hồi";

    private final LensProductRepository lensProductRepository = Mockito.mock(LensProductRepository.class);
    private final LensBlankConversionRepository conversionRepository =
            Mockito.mock(LensBlankConversionRepository.class);
    private final AdditionalServiceRepository serviceRepository = Mockito.mock(AdditionalServiceRepository.class);
    private final TechnicalLimitRepository limitRepository = Mockito.mock(TechnicalLimitRepository.class);

    private final RxOrder order = new RxOrder();
    private final List<String> warnings = new ArrayList<>();
    private LensProduct lens;
    private RxOrderPricingCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new RxOrderPricingCalculator(lensProductRepository, conversionRepository, serviceRepository,
                new RxOrderLineValidator(), new TechnicalLimitChecker(limitRepository, serviceRepository),
                new RxOrderItemBuilder());

        lens = LensProduct.builder().id(LENS_ID)
                .lensType(LensType.builder().id(1L).code("SV").name("Single vision").build())
                .refractiveIndex(RefractiveIndex.builder().id(2L).indexValue(new BigDecimal("1.56")).name("1.56")
                        .build())
                .retailPricePair(money(1_000_000)).retailPricePiece(money(600_000)).build();
        Mockito.when(lensProductRepository.findByIdAndStatus(LENS_ID, LensProductStatus.ACTIVE))
                .thenReturn(Optional.of(lens));
        Mockito.when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(1L);

        List<AdditionalService> selectable = List.of(
                service(PAIR_SERVICE_ID, "010001", 100_000, PriceUnit.PAIR),
                service(PIECE_SERVICE_ID, "010002", 50_000, PriceUnit.PIECE));
        Mockito.when(serviceRepository.findSelectableForLens(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.anyBoolean())).thenReturn(selectable);
        Mockito.when(serviceRepository.findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE))
                .thenReturn(Optional.of(service(13L, "015027", 275_000, PriceUnit.PIECE)));

        // SPH -6..+6, CYL -4..0, |SPH| + |CYL| <= 8
        limits(TechnicalLimit.builder().sphMin(new BigDecimal("-6.00")).sphMax(new BigDecimal("6.00"))
                .cylMin(new BigDecimal("-4.00")).cylMax(BigDecimal.ZERO).mcomp(new BigDecimal("8.00")).build());

        order.setDiscountInput(DiscountInput.PERCENT);
        order.setDiscountPct(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("B12 [Abnormal]: Số lượng hai mắt đều bằng 0 bị từ chối (MSG-CM-38)")
    void bothQuantitiesZeroIsRefused() {
        assertRefused(request(eye(EyeSide.R, 0, "-1.00", "0"), eye(EyeSide.L, 0, "-1.00", "0")),
                ErrorCode.ORDER_QUANTITY_REQUIRED);
    }

    @Test
    @DisplayName("B13 [Boundary]: Một mắt số lượng 0 thì chỉ tạo một dòng SINGLE cho mắt còn lại")
    void oneEyeWithoutQuantityMakesASingleItem() {
        calculate(request(eye(EyeSide.R, 1, "-1.00", "0"), eye(EyeSide.L, 0, "-1.00", "0")));

        Assertions.assertThat(order.getItems()).hasSize(1);
        OrderItem item = order.getItems().get(0);
        Assertions.assertThat(item.getPairType()).isEqualTo(PairType.SINGLE);
        Assertions.assertThat(item.getEyes()).singleElement()
                .satisfies(eye -> Assertions.assertThat(eye.getSide()).isEqualTo(EyeSide.R));
        assertMoney(order.getRetailTotal(), 600_000);
    }

    @Test
    @DisplayName("N1 [Normal]: R = 2, L = 1 tách thành 1 PAIR và 1 SINGLE, mỗi dòng đúng giá")
    void unevenQuantitiesSplitIntoPairAndSingle() {
        calculate(request(eye(EyeSide.R, 2, "-1.00", "0"), eye(EyeSide.L, 1, "-1.00", "0")));

        Assertions.assertThat(order.getItems()).extracting(OrderItem::getPairType)
                .containsExactly(PairType.PAIR, PairType.SINGLE);
        assertMoney(order.getItems().get(0).getLineTotal(), 1_000_000);
        assertMoney(order.getItems().get(1).getLineTotal(), 600_000);
        assertMoney(order.getRetailTotal(), 1_600_000);
    }

    @Test
    @DisplayName("C2 [Boundary]: RX đúng bằng giới hạn thì không đánh dấu, không thêm phí, không ghi chú")
    void prescriptionAtTheLimitIsNotMarked() {
        calculate(request(eye(EyeSide.R, 1, "-6.00", "-2.00"), eye(EyeSide.L, 1, "-4.00", "-4.00")));

        Assertions.assertThat(order.isOverLimitFlag()).isFalse();
        Assertions.assertThat(order.getItems().get(0).getServices()).isEmpty();
        Assertions.assertThat(order.getNote()).isNull();
        Assertions.assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("C3a [Abnormal]: Vượt giới hạn mà chưa xác nhận thì hỏi xác nhận (MSG-CM-06)")
    void overLimitWithoutConfirmationIsRefused() {
        assertRefused(request(eye(EyeSide.R, 1, "-6.25", "0"), eye(EyeSide.L, 1, "-1.00", "0")),
                ErrorCode.OVER_LIMIT_CONFIRMATION_REQUIRED);
    }

    @Test
    @DisplayName("C3b, C5 [Abnormal]: Một mắt vượt, đã xác nhận: đánh dấu đơn, phí 015027 cho 1 tròng, thêm ghi chú")
    void oneConfirmedOverLimitEyeMarksTheOrder() {
        order.setNote("Giao buổi sáng");
        SubmitRxOrderRequest request = request(
                eye(EyeSide.R, 1, "-6.25", "0"), eye(EyeSide.L, 1, "-1.00", "0"));
        request.setOverLimitConfirmed(true);

        calculate(request);

        Assertions.assertThat(order.isOverLimitFlag()).isTrue();
        Assertions.assertThat(order.getNote()).isEqualTo("Giao buổi sáng\n" + OVER_LIMIT_NOTE);
        OrderItem item = order.getItems().get(0);
        Assertions.assertThat(item.getEyes()).filteredOn(eye -> eye.isOverLimit()).singleElement()
                .satisfies(eye -> Assertions.assertThat(eye.getSide()).isEqualTo(EyeSide.R));
        Assertions.assertThat(item.getServices()).singleElement().satisfies(line -> {
            Assertions.assertThat(line.getAdditionalService().getServiceCode()).isEqualTo("015027");
            Assertions.assertThat(line.getQuantity()).isEqualTo(1);
        });
        assertMoney(order.getRetailTotal(), 1_275_000);
    }

    @Test
    @DisplayName("C6 [Abnormal]: Chưa cấu hình giới hạn vẫn nhận đơn, cảnh báo MSG-CM-29 và ghi chú cho xưởng")
    void missingLimitWarnsAndAsksForAReview() {
        limits();

        calculate(request(eye(EyeSide.R, 1, "-20.00", "0")));

        Assertions.assertThat(warnings).containsExactly("MSG-CM-29");
        Assertions.assertThat(order.isOverLimitFlag()).isFalse();
        Assertions.assertThat(order.getNote()).startsWith("Chưa cấu hình giới hạn kỹ thuật");
    }

    @Test
    @DisplayName("N6 [Normal]: Gửi lại đơn đã sửa về trong giới hạn thì ghi chú tự động cũ bị xóa")
    void outdatedReviewNoteIsRemoved() {
        order.setNote("Giao buổi sáng\n" + OVER_LIMIT_NOTE);

        calculate(request(eye(EyeSide.R, 1, "-1.00", "0")));

        Assertions.assertThat(order.getNote()).isEqualTo("Giao buổi sáng");
    }

    @Test
    @DisplayName("D2 [Abnormal]: Tròng không active bị từ chối (MSG-CM-21)")
    void inactiveLensIsRefused() {
        Mockito.when(lensProductRepository.findByIdAndStatus(LENS_ID, LensProductStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertRefused(pairRequest(), ErrorCode.LENS_COMBINATION_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("D3 [Abnormal]: Tròng không có giá bị từ chối (MSG-CM-21)")
    void lensWithoutPriceIsRefused() {
        lens.setRetailPricePair(null);

        assertRefused(pairRequest(), ErrorCode.LENS_COMBINATION_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("D6 [Abnormal]: Dịch vụ không tương thích với tròng bị từ chối")
    void incompatibleServiceIsRefused() {
        SubmitRxOrderRequest request = pairRequest();
        request.getItems().get(0).setServiceIds(List.of(99L));

        assertRefused(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("D7 [Normal]: Tổng giá lẻ gồm tròng, dịch vụ tính theo cặp và dịch vụ tính theo chiếc")
    void retailTotalIncludesPairAndPieceServices() {
        SubmitRxOrderRequest request = pairRequest();
        request.getItems().get(0).setServiceIds(List.of(PAIR_SERVICE_ID, PIECE_SERVICE_ID));

        calculate(request);

        // 1,000,000 + 100,000 x 1 pair + 50,000 x 2 pieces
        assertMoney(order.getRetailTotal(), 1_200_000);
        assertMoney(order.getTotalAmount(), 1_200_000);
    }

    @Test
    @DisplayName("E1 [Normal]: Sales nhập % chiết khấu thì tổng giá sỉ tính theo %")
    void percentDiscountGivesTheWholesaleTotal() {
        order.setDiscountPct(new BigDecimal("12.50"));

        calculate(pairRequest());

        assertMoney(order.getRetailTotal(), 1_000_000);
        assertMoney(order.getDiscountAmount(), 125_000);
        assertMoney(order.getTotalAmount(), 875_000);
    }

    @Test
    @DisplayName("E2 [Normal]: Sales nhập số tiền sau chiết khấu thì % được làm tròn 2 số thập phân")
    void netAmountGivesTheRoundedPercent() {
        order.setDiscountInput(DiscountInput.AMOUNT);
        SubmitRxOrderRequest request = pairRequest();
        request.setTotalAmount(money(666_667));

        calculate(request);

        Assertions.assertThat(order.getDiscountPct()).isEqualByComparingTo("33.33");
        assertMoney(order.getDiscountAmount(), 333_333);
        assertMoney(order.getTotalAmount(), 666_667);
    }

    private void calculate(SubmitRxOrderRequest request) {
        calculator.calculateTotal(order, request, warnings, null);
    }

    private void assertRefused(SubmitRxOrderRequest request, ErrorCode expected) {
        Assertions.assertThatThrownBy(() -> calculate(request)).isInstanceOfSatisfying(AppException.class,
                error -> Assertions.assertThat(error.getErrorCode()).isEqualTo(expected));
    }

    private static void assertMoney(BigDecimal actual, long expected) {
        Assertions.assertThat(actual).isEqualByComparingTo(money(expected));
    }

    private void limits(TechnicalLimit... limits) {
        Mockito.when(limitRepository.findApplicable(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any())).thenReturn(List.of(limits));
    }

    private static SubmitRxOrderRequest pairRequest() {
        return request(eye(EyeSide.R, 1, "-1.00", "0"), eye(EyeSide.L, 1, "-1.00", "0"));
    }

    private static SubmitRxOrderRequest request(OrderEyeRequest... eyes) {
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(LENS_ID);
        line.setEyes(List.of(eyes));

        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setItems(List.of(line));
        return request;
    }

    private static OrderEyeRequest eye(EyeSide side, int quantity, String sph, String cyl) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(side);
        eye.setQuantity(quantity);
        eye.setSph(new BigDecimal(sph));
        eye.setCyl(new BigDecimal(cyl));
        return eye;
    }

    private static AdditionalService service(long id, String code, long price, PriceUnit unit) {
        AdditionalService service = AdditionalService.builder().serviceCode(code).name(code)
                .retailPrice(money(price)).priceUnit(unit).build();
        service.setId(id);
        return service;
    }

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
