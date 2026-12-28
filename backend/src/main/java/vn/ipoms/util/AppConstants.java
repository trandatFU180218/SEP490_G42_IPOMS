package vn.ipoms.util;

import java.time.ZoneId;

public final class AppConstants {

    public static final String API_V1 = "/api/v1";

    public static final ZoneId ZONE_ID = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String DATE_PATTERN = "dd/MM/yyyy";
    public static final String DATE_TIME_PATTERN = "dd/MM/yyyy HH:mm:ss";

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    /** MSG-CM-08, for @Size(max = ...) on text fields; {max} is filled in by Bean Validation. */
    public static final String MAX_LENGTH_MESSAGE = "Exceeds the maximum length of {max} characters.";

    public static final String SYSTEM_USER = "system";

    private AppConstants() {
    }
}
