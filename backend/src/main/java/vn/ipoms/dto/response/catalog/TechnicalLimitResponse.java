package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

public record TechnicalLimitResponse(
        Long id,
        Long lensTypeId,
        String lensTypeCode,
        String lensTypeName,
        Long refractiveIndexId,
        String refractiveIndexName,
        Long lensDesignId,
        String lensDesignName,
        BigDecimal sphMin,
        BigDecimal sphMax,
        BigDecimal cylMin,
        BigDecimal cylMax,
        BigDecimal mcomp,
        boolean active,
        Integer version
) {
}
