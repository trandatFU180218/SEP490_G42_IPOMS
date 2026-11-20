package vn.ipoms.dto.response.catalog;

import java.util.List;

public record BlankImportResultResponse(boolean dryRun, String fileName, List<Row> rows,
        int added, int changed, int removed, int rejected, CatalogImportVersionResponse version,
        List<UnmappedLens> lensesWithoutBlank) {
    public record Row(String sheet, int row, String code, String name, String action, List<String> errors) { }
    public record UnmappedLens(Long id, String daisyCode, String nameDaisy) { }
}
