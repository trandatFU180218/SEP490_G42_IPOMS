package vn.ipoms.service.production;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tiện ích dùng chung cho phân trang, chuẩn hóa bộ lọc và mã công đoạn của Lab Leader, QC và Worker.
 */
public final class ProductionPageHelper {

    private ProductionPageHelper() {
    }

    /** Chuẩn hóa số trang (>= 0) và kích thước trang trong [1, MAX_PAGE_SIZE], giữ nguyên thứ tự sắp xếp. */
    public static Pageable normalize(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(AppConstants.DEFAULT_PAGE, AppConstants.DEFAULT_PAGE_SIZE);
        }
        int page = Math.max(0, pageable.getPageNumber());
        int size = pageable.getPageSize();
        if (size <= 0) {
            size = AppConstants.DEFAULT_PAGE_SIZE;
        } else if (size > AppConstants.MAX_PAGE_SIZE) {
            size = AppConstants.MAX_PAGE_SIZE;
        }
        return PageRequest.of(page, size, pageable.getSort());
    }

    /** Tên gọi cũ giữ lại để tương thích với các nơi đang gọi; uỷ quyền sang {@link #normalize(Pageable)}. */
    public static Pageable clamp(Pageable pageable) {
        return normalize(pageable);
    }

    /** Trả về bản sao Pageable không kèm Sort cho các query đã định nghĩa ORDER BY trực tiếp trong JPQL. */
    public static Pageable unsorted(Pageable pageable) {
        Pageable clamped = clamp(pageable);
        return PageRequest.of(clamped.getPageNumber(), clamped.getPageSize());
    }

    /** Chuyển từ khóa tìm kiếm thành mẫu SQL LIKE chữ thường, hoặc null nếu rỗng. */
    public static String toLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return "%" + keyword.trim().toLowerCase() + "%";
    }

    /** Cắt khoảng trắng và lọc bỏ phần tử rỗng từ danh sách tham số (hỗ trợ cả tham số lặp và chuỗi ngăn cách dấu phẩy). */
    public static List<String> normalizeTokens(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String item : raw) {
            if (item == null || item.isBlank()) {
                continue;
            }
            for (String part : item.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
        }
        return result;
    }

    /** Trả về danh sách token duy nhất đã cắt khoảng trắng và viết hoa từ tham số truy vấn. */
    public static Set<String> normalizeUpperTokens(List<String> raw) {
        Set<String> result = new LinkedHashSet<>();
        for (String token : normalizeTokens(raw)) {
            result.add(token.toUpperCase());
        }
        return result;
    }

    /** Cắt danh sách trong bộ nhớ theo vị trí offset và kích thước trang của Pageable. */
    public static <T> List<T> slice(List<T> list, Pageable pageable) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        int start = (int) pageable.getOffset();
        if (start >= list.size()) {
            return List.of();
        }
        int end = Math.min(start + pageable.getPageSize(), list.size());
        return list.subList(start, end);
    }

    /** Nguồn chuẩn duy nhất suy ra mã công đoạn từ entity ProductionStage. */
    public static String resolveStageCode(ProductionStage stage) {
        if (stage == null) {
            return "PREPARATION";
        }
        String name = stage.getName() != null ? stage.getName().trim() : "";
        if ("QC1".equalsIgnoreCase(name)) return "QC1";
        if ("QC2".equalsIgnoreCase(name)) return "QC2";
        if ("Printing".equalsIgnoreCase(name)) return "PRINTING";
        if ("Packing".equalsIgnoreCase(name)) return "PACKING";
        return stage.getStageCode();
    }
}
