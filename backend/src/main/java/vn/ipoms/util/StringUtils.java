package vn.ipoms.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class StringUtils {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private StringUtils() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    /** "Nguyễn Văn Đức" -> "Nguyen Van Duc"; useful for search keys and codes. */
    public static String removeVietnameseAccents(String value) {
        if (value == null) {
            return null;
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD);
        return DIACRITICS.matcher(normalized).replaceAll("").replace('đ', 'd').replace('Đ', 'D');
    }

    /** Lower-case, accent-free form used for case/accent-insensitive searches. */
    public static String toSearchKey(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : removeVietnameseAccents(trimmed).toLowerCase(Locale.ROOT);
    }
}
