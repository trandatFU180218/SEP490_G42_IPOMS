package vn.ipoms.service.catalog.impl;

import java.util.List;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.response.catalog.BlankImportDetailResponse;
import vn.ipoms.dto.response.catalog.BlankImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportVersionResponse;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.CatalogImport;
import vn.ipoms.entity.catalog.LensBlankConversion;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.BlankType;
import vn.ipoms.entity.enums.CatalogImportType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.excel.BlankCatalogWorkbook;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CatalogImportRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensMaterialRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.BlankImportService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class BlankImportServiceImpl implements BlankImportService {
    private final CatalogImportRepository importRepository;
    private final BlankRepository blankRepository;
    private final LensBlankConversionRepository conversionRepository;
    private final BlankCatalogWorkbook workbook;
    private final BrandRepository brandRepository;
    private final LensMaterialRepository materialRepository;
    private final RefractiveIndexRepository indexRepository;
    private final LensProductRepository lensRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public BlankImportResultResponse process(MultipartFile file, boolean dryRun) {
        var sheetRows = workbook.read(file);
        if (sheetRows.blanks().isEmpty()) throw new AppException(ErrorCode.CATALOG_IMPORT_HAS_ERRORS, 1);
        var brands = brandRepository.findAll().stream()
                .collect(Collectors.toMap(b -> key(b.getName()), b -> b, (first, second) -> first));
        var materials = materialRepository.findAll().stream()
                .collect(Collectors.toMap(m -> key(m.getName()), m -> m, (first, second) -> first));
        var indices = indexRepository.findAll();
        var lenses = lensRepository.findAll().stream()
                .collect(Collectors.toMap(l -> key(l.getDaisyCode()), l -> l, (first, second) -> first));
        Map<String, Blank> blanks = new LinkedHashMap<>();
        Map<LensProduct, List<Blank>> conversions = new LinkedHashMap<>();
        List<BlankImportResultResponse.Row> rows = new ArrayList<>();
        var seenCodes = new HashSet<String>();
        for (var row : sheetRows.blanks()) {
            String code = row.value(0);
            List<String> errors = new ArrayList<>();
            if (row.hasFormula()) errors.add("Use values instead of formulas.");
            if (code.isEmpty() || code.length() > 30) errors.add("Blank code must contain 1–30 characters.");
            if (!seenCodes.add(key(code))) errors.add("Duplicate blank code.");
            var brand = brands.get(key(row.value(1)));
            var material = materials.get(key(row.value(3)));
            // PENDING FILE-05: V11 requires both foreign keys. The behavior for empty Brand/Material needs confirmation.
            if (brand == null) errors.add("Brand must match an existing catalog value.");
            if (material == null) errors.add("Material must match an existing catalog value.");
            BigDecimal indexValue = parseNumber(row.value(2));
            var matches = indices.stream()
                    .filter(i -> indexValue != null && indexValue.compareTo(i.getIndexValue()) == 0)
                    .toList();
            // PENDING FILE-05: some indices share a numeric value. Ask for an unambiguous reference mapping.
            if (matches.size() != 1) errors.add("Index must match exactly one existing catalog value.");
            BigDecimal base = parseDecimal(row.value(4));
            Integer dia = parseDiameter(row.value(5));
            BigDecimal add = parseDecimal(row.value(6));
            BlankType type = parseType(row.value(7));
            if (base == null) errors.add("Base must be a valid decimal.");
            if (dia == null) errors.add("Dia must be a positive integer in millimeters.");
            if (type == null) errors.add("Type must be SV, FT, RT or PAL.");
            if (add == null && (!row.value(6).isEmpty() || (type != null && type != BlankType.SV))) {
                errors.add("ADD must be a valid decimal and is required for FT, RT and PAL.");
            }
            if (errors.isEmpty()) {
                blanks.put(key(code), Blank.builder().blankCode(code).brand(brand).refractiveIndex(matches.getFirst())
                        .lensMaterial(material).base(base).dia(dia).addPower(add).blankType(type).build());
            }
            rows.add(resultRow("Blanks", row, code, row.value(7), errors));
        }
        var seenMappings = new HashSet<List<String>>();
        for (var row : sheetRows.conversions()) {
            String daisyKey = key(row.value(0));
            String blankKey = key(row.value(1));
            LensProduct lens = lenses.get(daisyKey);
            Blank blank = blanks.get(blankKey);
            List<String> errors = new ArrayList<>();
            if (row.hasFormula()) errors.add("Use values instead of formulas.");
            if (lens == null) errors.add("Daisy code does not exist in the finished lens catalog.");
            if (blank == null) errors.add("Blank code does not reference a valid row in Blanks.");
            if (!seenMappings.add(List.of(daisyKey, blankKey))) errors.add("Duplicate conversion.");
            if (errors.isEmpty()) conversions.computeIfAbsent(lens, key -> new ArrayList<>()).add(blank);
            rows.add(resultRow("Conversion", row, row.value(0), row.value(1), errors));
        }
        int rejected = (int) rows.stream().filter(row -> !row.errors().isEmpty()).count();
        if (!dryRun && rejected > 0) throw new AppException(ErrorCode.CATALOG_IMPORT_HAS_ERRORS, rejected);
        var missing = lenses.values().stream().filter(lens -> !conversions.containsKey(lens))
                .filter(lens -> lens.getRetailPricePair() != null || lens.getRetailPricePiece() != null)
                .sorted(java.util.Comparator.comparing(LensProduct::getDaisyCode))
                .map(lens -> new BlankImportResultResponse.UnmappedLens(lens.getId(), lens.getDaisyCode(), lens.getNameDaisy()))
                .toList();
        String original = file.getOriginalFilename();
        String fileName = original == null ? "FILE-05.xlsx" : original.replace('\\', '/');
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
        if (fileName.isBlank() || fileName.length() > 255) throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR);
        var saved = dryRun ? null : persistVersion(fileName, rows.size(), blanks, conversions);
        return new BlankImportResultResponse(dryRun, fileName, rows, rows.size() - rejected, 0, 0,
                rejected, saved, missing);
    }

    private CatalogImportVersionResponse persistVersion(String fileName, int rowCount, Map<String, Blank> blanks,
            Map<LensProduct, List<Blank>> conversions) {
        var actor = SecurityUtils.getCurrentUserId().flatMap(userRepository::findById)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        int nextVersion = importRepository.findTopByImportTypeOrderByVersionNoDesc(CatalogImportType.BLANK)
                .map(current -> current.getVersionNo() + 1).orElse(1);
        importRepository.findByImportTypeAndCurrentTrue(CatalogImportType.BLANK).ifPresent(current -> {
            current.setCurrent(false);
            importRepository.saveAndFlush(current);
        });
        var source = importRepository.saveAndFlush(CatalogImport.builder().importType(CatalogImportType.BLANK)
                .versionNo(nextVersion).fileName(fileName).rowCount(rowCount).rowsChanged(rowCount)
                .current(true).importedBy(actor).build());
        blanks.values().forEach(blank -> blank.setCatalogImport(source));
        blankRepository.saveAll(blanks.values());
        conversions.forEach((lens, compatibleBlanks) -> conversionRepository.saveAll(compatibleBlanks.stream()
                .map(blank -> LensBlankConversion.builder().catalogImport(source).lensProduct(lens).blank(blank).build())
                .toList()));
        return version(source);
    }

    private BlankImportResultResponse.Row resultRow(String sheet, BlankCatalogWorkbook.Line line,
            String code, String name, List<String> errors) {
        return new BlankImportResultResponse.Row(sheet, line.number(), code, name,
                errors.isEmpty() ? "ADD" : "UNCHANGED", errors);
    }

    private String key(String value) { return value.strip().toLowerCase(Locale.ROOT); }

    private BigDecimal parseNumber(String value) {
        try { return new BigDecimal(value); }
        catch (NumberFormatException e) { return null; }
    }

    private BigDecimal parseDecimal(String value) {
        BigDecimal number = parseNumber(value);
        return number != null && number.stripTrailingZeros().scale() <= 2
                && number.abs().compareTo(new BigDecimal("100")) < 0 ? number : null;
    }

    private Integer parseDiameter(String value) {
        try {
            int number = new BigDecimal(value).intValueExact();
            return number > 0 && number <= Short.MAX_VALUE ? number : null;
        } catch (ArithmeticException | NumberFormatException e) { return null; }
    }

    private BlankType parseType(String value) {
        try { return BlankType.valueOf(value.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { return null; }
    }
    @Override public List<CatalogImportVersionResponse> getHistory(){return importRepository.findAllByImportTypeOrderByVersionNoDesc(CatalogImportType.BLANK).stream().map(this::version).toList();}
    @Override public BlankImportDetailResponse getDetail(Long id){CatalogImport source=importRepository.findByIdAndImportType(id,CatalogImportType.BLANK).orElseThrow(ResourceNotFoundException::new);var blanks=blankRepository.findByCatalogImportIdOrderByBlankCodeAsc(id).stream().map(b->new BlankImportDetailResponse.BlankRow(b.getId(),b.getBlankCode(),b.getBrand().getName(),b.getRefractiveIndex().getIndexValue(),b.getLensMaterial().getName(),b.getBase(),b.getDia(),b.getAddPower(),b.getBlankType())).toList();var conversions=conversionRepository.findByCatalogImportIdOrderByLensProductDaisyCodeAsc(id).stream().map(c->new BlankImportDetailResponse.ConversionRow(c.getLensProduct().getDaisyCode(),c.getLensProduct().getNameDaisy(),c.getBlank().getBlankCode())).toList();return BlankImportDetailResponse.builder().id(source.getId()).importType(source.getImportType()).versionNo(source.getVersionNo()).fileName(source.getFileName()).rowCount(source.getRowCount()).rowsChanged(source.getRowsChanged()).isCurrent(source.isCurrent()).importedBy(source.getImportedBy().getUsername()).importedAt(source.getImportedAt()).blankCount((long)blanks.size()).conversionCount((long)conversions.size()).blanks(blanks).conversions(conversions).build();}
    private CatalogImportVersionResponse version(CatalogImport source){return CatalogImportVersionResponse.builder().id(source.getId()).importType(source.getImportType()).versionNo(source.getVersionNo()).fileName(source.getFileName()).rowCount(source.getRowCount()).rowsChanged(source.getRowsChanged()).isCurrent(source.isCurrent()).importedBy(source.getImportedBy().getUsername()).importedAt(source.getImportedAt()).blankCount(blankRepository.countByCatalogImportId(source.getId())).conversionCount(conversionRepository.countByCatalogImportId(source.getId())).build();}
}
