package vn.ipoms.dto.request.order;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;

/** UC-DE-01 flows 5.2 and 11.1: a request that breaks one of these rules never reaches the service. */
class SubmitRxOrderRequestValidationTest {

    private static final String RIGHT_EYE = "items[0].eyes[0].";
    private static final String LEFT_EYE = "items[0].eyes[1].";

    private static ValidatorFactory factory;
    private static Validator validator;

    private SubmitRxOrderRequest request;
    private OrderEyeRequest right;
    private OrderEyeRequest left;

    @BeforeAll
    static void openValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    /** A valid order: both eyes SPH -1.00, CYL 0, no axis, no prism. */
    @BeforeEach
    void setUp() {
        right = eye(EyeSide.R);
        left = eye(EyeSide.L);
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(7L);
        line.setEyes(List.of(right, left));

        request = new SubmitRxOrderRequest();
        request.setRequestedDate(LocalDate.now().plusDays(1));
        request.setItems(List.of(line));
    }

    @Test
    @DisplayName("B3 [Abnormal]: Thiếu SPH bị từ chối")
    void sphIsRequired() {
        right.setSph(null);

        assertInvalidFields(RIGHT_EYE + "sph");
    }

    @Test
    @DisplayName("B4 [Abnormal]: Có prism mà thiếu hướng đáy bị từ chối")
    void prismNeedsABase() {
        right.setPrism(new BigDecimal("1.00"));

        assertInvalidFields(RIGHT_EYE + "prismBaseEntered");
    }

    @Test
    @DisplayName("B7 [Abnormal]: SPH không chia hết cho 0.25 bị từ chối")
    void sphMustBeAQuarterStep() {
        right.setSph(new BigDecimal("-1.30"));

        assertInvalidFields(RIGHT_EYE + "powerStepValid");
    }

    @ParameterizedTest(name = "AXIS = {0}, hợp lệ: {1}")
    @CsvSource({"-1, false", "0, true", "180, true", "181, false"})
    @DisplayName("B8, B9 [Boundary]: AXIS chỉ nhận từ 0 đến 180")
    void axisRange(int axis, boolean valid) {
        right.setCyl(new BigDecimal("-0.50"));
        right.setAxis(axis);

        if (valid) {
            assertValid();
        } else {
            assertInvalidFields(RIGHT_EYE + "axis");
        }
    }

    @Test
    @DisplayName("B10 [Abnormal]: CYL khác 0 mà AXIS trống bị từ chối (MSG-CM-07)")
    void axisIsRequiredWithCyl() {
        right.setCyl(new BigDecimal("-0.50"));

        assertInvalidFields(RIGHT_EYE + "axisValid");
    }

    @Test
    @DisplayName("B11 [Normal]: CYL = 0, AXIS trống, không có prism là hợp lệ")
    void axisAndPrismAreOptionalWithoutCyl() {
        assertValid();
    }

    @Test
    @DisplayName("B14 [Abnormal]: Chỉ mắt trái sai thì lỗi nằm đúng ở mắt trái")
    void theErrorPointsAtTheLeftEye() {
        left.setSph(null);

        assertInvalidFields(LEFT_EYE + "sph");
    }

    @ParameterizedTest(name = "{0} ký tự, hợp lệ: {1}")
    @CsvSource({"500, true", "501, false"})
    @DisplayName("N5 [Boundary]: Ghi chú tối đa 500 ký tự")
    void noteLength(int length, boolean valid) {
        request.setNote("a".repeat(length));

        if (valid) {
            assertValid();
        } else {
            assertInvalidFields("note");
            Assertions.assertThat(validator.validate(request).iterator().next().getMessage())
                    .isEqualTo("Exceeds the maximum length of 500 characters.");
        }
    }

    @Test
    @DisplayName("N17 [Abnormal]: PD không chia hết cho 0.5 bị từ chối")
    void pdMustBeAHalfStep() {
        right.setPdFar(new BigDecimal("31.3"));

        assertInvalidFields(RIGHT_EYE + "pdStepValid");
    }

    @Test
    @DisplayName("N18 [Abnormal]: Có hướng đáy mà thiếu prism bị từ chối")
    void aBaseNeedsPrism() {
        right.setPrismBaseIn(new BigDecimal("1.00"));

        assertInvalidFields(RIGHT_EYE + "prismEntered");
    }

    @Test
    @DisplayName("N19 [Abnormal]: Hai hướng đáy ngược nhau bị từ chối")
    void opposingBasesAreRefused() {
        right.setPrism(new BigDecimal("1.00"));
        right.setPrismBaseIn(new BigDecimal("1.00"));
        right.setPrismBaseOut(new BigDecimal("1.00"));

        assertInvalidFields(RIGHT_EYE + "opposingPrismBaseValid");
    }

    @Test
    @DisplayName("N20 [Abnormal]: Một mắt nhập hai lần trong cùng dòng bị từ chối")
    void theSameEyeTwiceIsRefused() {
        left.setSide(EyeSide.R);

        assertInvalidFields("items[0].eyeSideUnique");
    }

    @Test
    @DisplayName("N21 [Abnormal]: Chọn nhập số tiền mà gửi % chiết khấu bị từ chối")
    void amountInputDoesNotTakeAPercent() {
        request.setDiscountInput(DiscountInput.AMOUNT);
        request.setDiscountPct(new BigDecimal("10"));

        assertInvalidFields("discountInputValid");
    }

    private void assertValid() {
        Assertions.assertThat(validator.validate(request)).isEmpty();
    }

    /** Exactly these fields are invalid, no other. */
    private void assertInvalidFields(String... fields) {
        Assertions.assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder(fields);
    }

    private static OrderEyeRequest eye(EyeSide side) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(side);
        eye.setQuantity(1);
        eye.setSph(new BigDecimal("-1.00"));
        eye.setCyl(BigDecimal.ZERO);
        return eye;
    }
}
