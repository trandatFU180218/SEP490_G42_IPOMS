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
 * Shared pagination, filter normalization and stage-code helpers for Lab Leader, QC and Worker modules.
 */
public final class ProductionPageHelper {

    private ProductionPageHelper() {
    }

    /** Normalizes page number (>= 0) and page size into [1, MAX_PAGE_SIZE], preserving sort. */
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

    /** Alias kept for existing callers; delegates to {@link #normalize(Pageable)}. */
    public static Pageable clamp(Pageable pageable) {
        return normalize(pageable);
    }

    /** Returns an unsorted copy of the pageable for queries that define ORDER BY directly in JPQL. */
    public static Pageable unsorted(Pageable pageable) {
        Pageable clamped = clamp(pageable);
        return PageRequest.of(clamped.getPageNumber(), clamped.getPageSize());
    }

    /** Converts a search keyword into a lowercase SQL LIKE pattern, or null when blank. */
    public static String toLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return "%" + keyword.trim().toLowerCase() + "%";
    }

    /** Trims non-blank tokens from a query-param list (handles both repeated params and comma values). */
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

    /** Returns trimmed, uppercased unique tokens from a query-param list. */
    public static Set<String> normalizeUpperTokens(List<String> raw) {
        Set<String> result = new LinkedHashSet<>();
        for (String token : normalizeTokens(raw)) {
            result.add(token.toUpperCase());
        }
        return result;
    }

    /** Slices an in-memory list according to pageable offset and page size. */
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

    /** Single source of truth for stage code from a ProductionStage entity. */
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
