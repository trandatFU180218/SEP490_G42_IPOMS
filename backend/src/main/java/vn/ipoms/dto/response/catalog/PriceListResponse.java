package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;
import vn.ipoms.entity.enums.PriceListStatus;

@Builder
public record PriceListResponse(
        Long id, String versionCode, LocalDate effectiveFrom, PriceListStatus status,
        String applicability, int itemCount, int missingPriceCount,
        Long createdBy, LocalDateTime createdAt, UserRef publishedBy, LocalDateTime publishedAt,
        List<Item> items, Integer version) {
    public record UserRef(Long id, String username) { }
    public record Item(Long id, Long lensProductId, Long additionalServiceId,
                       String code, String name, BigDecimal retailPricePair,
                       BigDecimal retailPricePiece) { }
}
