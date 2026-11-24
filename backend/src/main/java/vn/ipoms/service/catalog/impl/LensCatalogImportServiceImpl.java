package vn.ipoms.service.catalog.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.response.catalog.CatalogImportErrorResponse;
import vn.ipoms.dto.response.catalog.CatalogImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportValidationResponse;
import vn.ipoms.dto.response.catalog.CatalogImportHistoryResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.CatalogImport;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensColor;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.VisionZone;
import vn.ipoms.entity.enums.CatalogImportMode;
import vn.ipoms.entity.enums.CatalogImportType;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelImporter;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CatalogImportRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.catalog.LensColorRepository;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensMaterialRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.VisionZoneRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.LensCatalogImportService;

import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LensCatalogImportServiceImpl implements LensCatalogImportService {

    private static final int FILE_01_COLUMN_COUNT = 13;
    private static final String[] FILE_01_HEADERS = {"Tên Daisy", "Mã phần mềm Daisy", "Tên ghép LW",
            "Brand", "Loại tròng", "Thiết kế tròng", "Vùng nhìn ưu tiên", "Chiết suất",
            "Vật liệu tròng", "Lớp phủ/tính năng", "Màu sắc đổi màu",
            "Đơn giá (cặp) có VAT", "Đơn giá (chiếc) có VAT"};

    private final ExcelImporter excelImporter;
    private final LensProductRepository lensProductRepository;
    private final CatalogImportRepository catalogImportRepository;
    private final UserRepository userRepository;
    private final BrandRepository brandRepository;
    private final LensTypeRepository lensTypeRepository;
    private final LensDesignRepository lensDesignRepository;
    private final VisionZoneRepository visionZoneRepository;
    private final RefractiveIndexRepository refractiveIndexRepository;
    private final LensMaterialRepository lensMaterialRepository;
    private final CoatingRepository coatingRepository;
    private final LensColorRepository lensColorRepository;

    @Override
    public CatalogImportValidationResponse validate(MultipartFile file, CatalogImportMode mode) {
        return validateFile(file, mode).response();
    }

    @Override
    public List<CatalogImportHistoryResponse> getHistory() {
        return catalogImportRepository.findAllByImportTypeOrderByVersionNoDesc(CatalogImportType.LENS)
                .stream().map(item -> new CatalogImportHistoryResponse(item.getId(), item.getVersionNo(),
                        item.getFileName(), item.getRowCount(), item.getRowsChanged(), item.isCurrent(),
                        item.getImportedBy().getId(), item.getImportedBy().getUsername(), item.getImportedAt()))
                .toList();
    }

    @Override
    public byte[] createTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("TRA CỨU TRÒNG RX");
            var header = sheet.createRow(0);
            for (int i = 0; i < FILE_01_HEADERS.length; i++) {
                header.createCell(i).setCellValue(FILE_01_HEADERS[i]);
                sheet.autoSizeColumn(i);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR, exception);
        }
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.IMPORT, entity = "LensProduct", reasonArgument = 2, reasonRequired = false)
    public CatalogImportResultResponse importCatalog(MultipartFile file, CatalogImportMode mode, String reason) {
        Validation validation = validateFile(file, mode);
        if (!validation.errors().isEmpty()) {
            throw new AppException(ErrorCode.CATALOG_IMPORT_HAS_ERRORS, validation.errors().size());
        }

        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        int nextVersion = catalogImportRepository
                .findTopByImportTypeOrderByVersionNoDesc(CatalogImportType.LENS)
                .map(current -> current.getVersionNo() + 1).orElse(1);

        catalogImportRepository.findByImportTypeAndCurrentTrue(CatalogImportType.LENS)
                .ifPresent(current -> {
                    current.setCurrent(false);
                    catalogImportRepository.saveAndFlush(current);
                });
        CatalogImport catalogImport = catalogImportRepository.saveAndFlush(CatalogImport.builder()
                .importType(CatalogImportType.LENS)
                .versionNo(nextVersion)
                .fileName(safeFileName(file))
                .rowCount(validation.rows().size())
                .rowsChanged(validation.rows().size())
                .current(true)
                .importedBy(actor)
                .build());

        List<LensProduct> products = new ArrayList<>();
        for (ParsedRow row : validation.rows()) {
            LensProduct product = row.existing() == null ? LensProduct.builder()
                    .daisyCode(row.daisyCode())
                    .createdBy(actorId)
                    .build() : row.existing();
            product.setNameDaisy(row.nameDaisy());
            product.setLwCode(blankToNull(row.lwCode()));
            product.setBrand(row.brand());
            product.setLensType(row.lensType());
            product.setLensDesign(row.lensDesign());
            product.setVisionZone(row.visionZone());
            product.setRefractiveIndex(row.refractiveIndex());
            product.setLensMaterial(row.lensMaterial());
            product.setCoating(row.coating());
            product.setLensColor(row.lensColor());
            product.setRetailPricePair(row.pricePair());
            product.setRetailPricePiece(row.pricePiece());
            product.setStatus(row.pricePair() == null && row.pricePiece() == null
                    ? LensProductStatus.HIDDEN : LensProductStatus.ACTIVE);
            product.setCatalogImport(catalogImport);
            product.setUpdatedBy(actorId);
            products.add(product);
        }
        lensProductRepository.saveAllAndFlush(products);
        return new CatalogImportResultResponse(catalogImport.getId(), nextVersion,
                catalogImport.getFileName(), catalogImport.getRowCount(), catalogImport.getRowsChanged());
    }

    private Validation validateFile(MultipartFile file, CatalogImportMode mode) {
        validateFileMetadata(file);
        List<List<String>> sourceRows;
        try {
            List<String> actualHeader = excelImporter.readHeader(file.getInputStream());
            List<Integer> columnIndexes = resolveColumnIndexes(actualHeader);
            sourceRows = excelImporter.read(file.getInputStream(), raw -> columnIndexes.stream()
                    .map(column -> column < raw.size() ? raw.get(column) : "")
                    .toList());
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof AppException appException) {
                throw appException;
            }
            throw new AppException(ErrorCode.INVALID_CATALOG_FILE, exception);
        }

        List<CatalogImportErrorResponse> errors = new ArrayList<>();
        List<ParsedRow> rows = new ArrayList<>();
        Set<String> fileCodes = new HashSet<>();
        int creates = 0;
        int updates = 0;
        int hidden = 0;
        if (sourceRows.isEmpty()) {
            errors.add(error(1, "File", "", "The workbook contains no product rows."));
        }
        for (int index = 0; index < sourceRows.size(); index++) {
            int excelRow = index + 2;
            List<String> values = new ArrayList<>(sourceRows.get(index));
            while (values.size() < FILE_01_COLUMN_COUNT) {
                values.add("");
            }
            if (values.size() > FILE_01_COLUMN_COUNT) {
                values = values.subList(0, FILE_01_COLUMN_COUNT);
            }
            String name = required(values.get(0), excelRow, "Tên Daisy", errors);
            String code = required(values.get(1), excelRow, "Mã phần mềm Daisy", errors);
            String normalizedCode = code.toLowerCase(Locale.ROOT);
            if (!code.isBlank() && !fileCodes.add(normalizedCode)) {
                errors.add(error(excelRow, "Mã phần mềm Daisy", code, "Duplicate Daisy code in file."));
            }
            Optional<LensProduct> existing = code.isBlank() ? Optional.empty()
                    : lensProductRepository.findByDaisyCodeIgnoreCase(code);
            if (mode == CatalogImportMode.CREATE_ONLY && existing.isPresent()) {
                errors.add(error(excelRow, "Mã phần mềm Daisy", code,
                        "Daisy code already exists in create-only mode."));
            }

            Brand brand = lookup(values.get(3), excelRow, "Brand", errors,
                    brandRepository::findByNameIgnoreCase);
            LensType lensType = lookup(values.get(4), excelRow, "Loại tròng", errors,
                    lensTypeRepository::findByNameIgnoreCase);
            LensDesign design = lookup(values.get(5), excelRow, "Thiết kế tròng", errors,
                    lensDesignRepository::findByNameIgnoreCase);
            VisionZone vision = lookup(values.get(6), excelRow, "Vùng nhìn ưu tiên", errors,
                    visionZoneRepository::findByNameIgnoreCase);
            RefractiveIndex refractiveIndex = lookup(values.get(7), excelRow, "Chiết suất", errors,
                    refractiveIndexRepository::findByNameIgnoreCase);
            LensMaterial material = lookup(values.get(8), excelRow, "Vật liệu tròng", errors,
                    lensMaterialRepository::findByNameIgnoreCase);
            Coating coating = lookup(values.get(9), excelRow, "Lớp phủ/tính năng", errors,
                    coatingRepository::findByNameIgnoreCase);
            LensColor color = values.get(10).isBlank() ? null
                    : lookup(values.get(10), excelRow, "Màu sắc đổi màu", errors,
                    lensColorRepository::findByNameIgnoreCase);
            BigDecimal pair = price(values.get(11), excelRow, "Đơn giá (cặp)", errors);
            BigDecimal piece = price(values.get(12), excelRow, "Đơn giá (chiếc)", errors);

            if (existing.isPresent()) {
                updates++;
            } else {
                creates++;
            }
            if (pair == null && piece == null) {
                hidden++;
            }
            rows.add(new ParsedRow(name, code, values.get(2).trim(), brand, lensType, design,
                    vision, refractiveIndex, material, coating, color, pair, piece,
                    existing.orElse(null)));
        }
        CatalogImportValidationResponse response = new CatalogImportValidationResponse(sourceRows.size(),
                creates, updates, hidden, errors.isEmpty(), List.copyOf(errors));
        return new Validation(List.copyOf(rows), List.copyOf(errors), response);
    }

    private void validateFileMetadata(MultipartFile file) {
        String name = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || name == null
                || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new AppException(ErrorCode.INVALID_CATALOG_FILE);
        }
    }

    /** FILE-01 may contain documented ignored columns; map the 13 used columns by header. */
    private List<Integer> resolveColumnIndexes(List<String> actualHeader) {
        List<Integer> indexes = new ArrayList<>();
        for (String expected : FILE_01_HEADERS) {
            int match = -1;
            for (int i = 0; i < actualHeader.size(); i++) {
                if (expected.equalsIgnoreCase(actualHeader.get(i).trim())) {
                    if (match >= 0) {
                        throw new AppException(ErrorCode.INVALID_CATALOG_FILE);
                    }
                    match = i;
                }
            }
            if (match < 0) {
                throw new AppException(ErrorCode.INVALID_CATALOG_FILE);
            }
            indexes.add(match);
        }
        return indexes;
    }

    private String required(String raw, int row, String column,
                            List<CatalogImportErrorResponse> errors) {
        String value = raw == null ? "" : raw.trim();
        if (value.isBlank()) {
            errors.add(error(row, column, value, "Required value is missing."));
        }
        return value;
    }

    private <T> T lookup(String raw, int row, String column,
                         List<CatalogImportErrorResponse> errors,
                         Function<String, Optional<T>> finder) {
        String value = required(raw, row, column, errors);
        if (value.isBlank()) {
            return null;
        }
        Optional<T> found = finder.apply(value);
        if (found.isEmpty()) {
            errors.add(error(row, column, value, "Unknown lookup value."));
        }
        return found.orElse(null);
    }

    private BigDecimal price(String raw, int row, String column,
                             List<CatalogImportErrorResponse> errors) {
        String value = raw == null ? "" : raw.trim();
        if (value.isBlank() || "x".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            String normalized = value.replace(",", "").replace(".", "").replace(" ", "");
            BigDecimal price = new BigDecimal(normalized);
            if (price.signum() <= 0 || price.precision() > 15) {
                throw new NumberFormatException();
            }
            return price;
        } catch (NumberFormatException exception) {
            errors.add(error(row, column, value, "Price must be a positive whole VND amount, x or blank."));
            return null;
        }
    }

    private CatalogImportErrorResponse error(int row, String column, String value, String message) {
        return new CatalogImportErrorResponse(row, column, value, message);
    }

    private String safeFileName(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null) {
            return "lens-catalog.xlsx";
        }
        String normalized = name.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record ParsedRow(String nameDaisy, String daisyCode, String lwCode,
                             Brand brand, LensType lensType, LensDesign lensDesign,
                             VisionZone visionZone, RefractiveIndex refractiveIndex,
                             LensMaterial lensMaterial, Coating coating, LensColor lensColor,
                             BigDecimal pricePair, BigDecimal pricePiece, LensProduct existing) {
    }

    private record Validation(List<ParsedRow> rows,
                              List<CatalogImportErrorResponse> errors,
                              CatalogImportValidationResponse response) {
    }
}
