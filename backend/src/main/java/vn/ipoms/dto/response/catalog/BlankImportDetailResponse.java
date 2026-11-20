package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Builder;
import vn.ipoms.entity.enums.BlankType;
import vn.ipoms.entity.enums.CatalogImportType;

@Builder
public record BlankImportDetailResponse(Long id, CatalogImportType importType, Integer versionNo,
        String fileName, Integer rowCount, Integer rowsChanged, boolean isCurrent,
        String importedBy, LocalDateTime importedAt, Long blankCount, Long conversionCount,
        List<BlankRow> blanks, List<ConversionRow> conversions) {
    public record BlankRow(Long id,String blankCode,String brandName,BigDecimal refractiveIndex,
                           String materialName,BigDecimal base,Integer dia,BigDecimal addPower,BlankType blankType) { }
    public record ConversionRow(String daisyCode,String nameDaisy,String blankCode) { }
}
