package vn.ipoms.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

public final class NumberUtils {

    private static final Locale VI_VN = Locale.of("vi", "VN");

    private NumberUtils() {
    }

    /** 1250000 -> "1.250.000 ₫" */
    public static String formatVnd(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return NumberFormat.getCurrencyInstance(VI_VN).format(amount.setScale(0, RoundingMode.HALF_UP));
    }

    public static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal roundMoney(BigDecimal value) {
        return value == null ? null : value.setScale(0, RoundingMode.HALF_UP);
    }

    /** Percentage of part over total with two decimals; 0 when total is zero. */
    public static BigDecimal percent(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(part * 100.0 / total).setScale(2, RoundingMode.HALF_UP);
    }
}
