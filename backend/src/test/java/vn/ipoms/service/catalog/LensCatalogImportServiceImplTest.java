package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;

import vn.ipoms.dto.response.catalog.CatalogImportErrorResponse;
import vn.ipoms.dto.response.catalog.CatalogImportHistoryResponse;
import vn.ipoms.dto.response.catalog.CatalogImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportValidationResponse;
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
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.LensCatalogImportServiceImpl;

/** Unit tests of LensCatalogImportServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class LensCatalogImportServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final String[] HEADERS = {"Tên Daisy", "Mã phần mềm Daisy", "Tên ghép LW", "Brand", "Loại tròng",
            "Thiết kế tròng", "Vùng nhìn ưu tiên", "Chiết suất", "Vật liệu tròng", "Lớp phủ/tính năng",
            "Màu sắc đổi màu", "Đơn giá (cặp) có VAT", "Đơn giá (chiếc) có VAT"};
    private static final String[] LENS = {"Lens 1", "L001", "LW1", "ZENOPTIC", "Single vision", "Aspheric", "Far",
            "1.60", "MR-8", "Coat One", "Grey", "500,000", "260.000"};
    private static final int CODE = 1;
    private static final int LW_CODE = 2;
    private static final int COLOR = 10;
    private static final int PAIR = 11;
    private static final int PIECE = 12;

    @Spy private ExcelImporter excelImporter = new ExcelImporter();
    @Mock private LensProductRepository lensProductRepository;
    @Mock private CatalogImportRepository catalogImportRepository;
    @Mock private UserRepository userRepository;
    @Mock private BrandRepository brandRepository;
    @Mock private LensTypeRepository lensTypeRepository;
    @Mock private LensDesignRepository lensDesignRepository;
    @Mock private VisionZoneRepository visionZoneRepository;
    @Mock private RefractiveIndexRepository refractiveIndexRepository;
    @Mock private LensMaterialRepository lensMaterialRepository;
    @Mock private CoatingRepository coatingRepository;
    @Mock private LensColorRepository lensColorRepository;

    @InjectMocks private LensCatalogImportServiceImpl service;

    @BeforeEach
    void setUp() {
        lenient().when(brandRepository.findByNameIgnoreCase("ZENOPTIC"))
                .thenReturn(Optional.of(new Brand(1L, "ZENOPTIC")));
        lenient().when(lensTypeRepository.findByNameIgnoreCase("Single vision"))
                .thenReturn(Optional.of(LensType.builder().id(1L).build()));
        lenient().when(lensDesignRepository.findByNameIgnoreCase("Aspheric"))
                .thenReturn(Optional.of(LensDesign.builder().id(1L).build()));
        lenient().when(visionZoneRepository.findByNameIgnoreCase("Far"))
                .thenReturn(Optional.of(VisionZone.builder().id(1L).build()));
        lenient().when(refractiveIndexRepository.findByNameIgnoreCase("1.60"))
                .thenReturn(Optional.of(RefractiveIndex.builder().id(1L).build()));
        lenient().when(lensMaterialRepository.findByNameIgnoreCase("MR-8"))
                .thenReturn(Optional.of(LensMaterial.builder().id(1L).build()));
        lenient().when(coatingRepository.findByNameIgnoreCase("Coat One"))
                .thenReturn(Optional.of(Coating.builder().id(1L).build()));
        lenient().when(lensColorRepository.findByNameIgnoreCase("Grey"))
                .thenReturn(Optional.of(LensColor.builder().id(1L).name("Grey").build()));
        lenient().when(catalogImportRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- validate ----------

    @Test
    @DisplayName("UTC001 validate: a new lens and an existing lens")
    void countsTheNewAndTheChangedLenses() throws Exception {
        when(lensProductRepository.findByDaisyCodeIgnoreCase("L001")).thenReturn(Optional.empty());
        when(lensProductRepository.findByDaisyCodeIgnoreCase("l002")).thenReturn(Optional.of(new LensProduct()));
        String[] existing = lensRow(CODE, "l002");
        existing[PAIR] = "";
        existing[PIECE] = "x";

        assertThat(validateRows(LENS, existing))
                .isEqualTo(new CatalogImportValidationResponse(2, 1, 1, 1, true, List.of()));
    }

    @Test
    @DisplayName("UTC002 validate: the columns are in another order")
    void findsTheColumnsByTheirHeader() throws Exception {
        List<String> headers = new ArrayList<>(List.of(HEADERS));
        List<String> row = new ArrayList<>(List.of(LENS));
        headers.add("Ghi chú");
        row.add("ignored");
        Collections.reverse(headers);
        Collections.reverse(row);
        MockMultipartFile file = excelFile("FILE-01.xlsx", headers.toArray(String[]::new),
                row.toArray(String[]::new));

        assertThat(service.validate(file, CatalogImportMode.CREATE_UPDATE).valid()).isTrue();
    }

    @Test
    @DisplayName("UTC003 validate: the row ends before the price columns")
    void acceptsAShortRow() throws Exception {
        assertThat(validateRows(Arrays.copyOf(LENS, COLOR)))
                .isEqualTo(new CatalogImportValidationResponse(1, 1, 0, 1, true, List.of()));
    }

    @Test
    @DisplayName("UTC004 validate: no data row")
    void refusesAFileWithoutLens() throws Exception {
        assertThat(validateRows().errors()).containsExactly(
                new CatalogImportErrorResponse(1, "File", "", "The workbook contains no product rows."));
    }

    @Test
    @DisplayName("UTC005 validate: file = null")
    void needsAFile() {
        assertFileRefused(null, ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC006 validate: the file is empty")
    void refusesAnEmptyFile() throws Exception {
        assertFileRefused(new MockMultipartFile("file", "FILE-01.xlsx", null, new byte[0]),
                ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC007 validate: the file has no name")
    void refusesAFileWithoutName() {
        MultipartFile file = mock(MultipartFile.class);

        assertFileRefused(file, ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC008 validate: the file is not .xlsx")
    void refusesAnotherFileType() throws Exception {
        assertFileRefused(excelFile("FILE-01.xls", HEADERS, LENS), ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC009 validate: the content is not a workbook")
    void refusesATextFileNamedXlsx() throws Exception {
        assertFileRefused(new MockMultipartFile("file", "FILE-01.xlsx", null, "text".getBytes()),
                ErrorCode.EXCEL_PROCESSING_ERROR);
    }

    @Test
    @DisplayName("UTC010 validate: the file cannot be read")
    void reportsAnUnreadableFile() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("FILE-01.xlsx");
        when(file.getInputStream()).thenThrow(new IOException("disk"));

        assertFileRefused(file, ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC011 validate: a column is missing")
    void refusesAMissingColumn() throws Exception {
        assertFileRefused(excelFile("FILE-01.xlsx", Arrays.copyOf(HEADERS, PIECE), LENS),
                ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC012 validate: a column appears twice")
    void refusesADuplicateColumn() throws Exception {
        String[] headers = Arrays.copyOf(HEADERS, HEADERS.length + 1);
        headers[HEADERS.length] = "Brand";

        assertFileRefused(excelFile("FILE-01.xlsx", headers, LENS), ErrorCode.INVALID_CATALOG_FILE);
    }

    @Test
    @DisplayName("UTC013 validate: the required values are empty")
    void reportsEveryMissingValue() throws Exception {
        CatalogImportValidationResponse response = validateRows(new String[] {"", "", "LW1"});

        assertThat(response.valid()).isFalse();
        assertThat(response.errors()).extracting(CatalogImportErrorResponse::column).containsExactly("Tên Daisy",
                "Mã phần mềm Daisy", "Brand", "Loại tròng", "Thiết kế tròng", "Vùng nhìn ưu tiên", "Chiết suất",
                "Vật liệu tròng", "Lớp phủ/tính năng");
        assertThat(response.errors()).extracting(CatalogImportErrorResponse::message)
                .containsOnly("Required value is missing.");
    }

    @Test
    @DisplayName("UTC014 validate: the same code twice")
    void refusesADuplicateCodeInTheFile() throws Exception {
        assertThat(validateRows(LENS, lensRow(CODE, "l001")).errors()).containsExactly(
                new CatalogImportErrorResponse(3, "Mã phần mềm Daisy", "l001", "Duplicate Daisy code in file."));
    }

    @Test
    @DisplayName("UTC015 validate: CREATE_ONLY and the lens exists")
    void refusesAnExistingLensInCreateOnlyMode() throws Exception {
        when(lensProductRepository.findByDaisyCodeIgnoreCase("L001")).thenReturn(Optional.of(new LensProduct()));

        assertThat(service.validate(catalogFile(LENS), CatalogImportMode.CREATE_ONLY).errors())
                .containsExactly(new CatalogImportErrorResponse(2, "Mã phần mềm Daisy", "L001",
                        "Daisy code already exists in create-only mode."));
    }

    @Test
    @DisplayName("UTC016 validate: CREATE_ONLY and the lens is new")
    void acceptsANewLensInCreateOnlyMode() throws Exception {
        assertThat(service.validate(catalogFile(LENS), CatalogImportMode.CREATE_ONLY).valid()).isTrue();
    }

    @Test
    @DisplayName("UTC017 validate: the color is unknown")
    void refusesAnUnknownCatalogValue() throws Exception {
        assertThat(validateRows(lensRow(COLOR, "Pink")).errors()).containsExactly(
                new CatalogImportErrorResponse(2, "Màu sắc đổi màu", "Pink", "Unknown lookup value."));
    }

    @Test
    @DisplayName("UTC018 validate: price = 1")
    void acceptsTheSmallestPrice() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "1")).errors()).isEmpty();
    }

    @Test
    @DisplayName("UTC019 validate: price = 0")
    void refusesAZeroPrice() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "0")).errors()).containsExactly(
                new CatalogImportErrorResponse(2, "Đơn giá (cặp)", "0",
                        "Price must be a positive whole VND amount, x or blank."));
    }

    @Test
    @DisplayName("UTC020 validate: price is negative")
    void refusesANegativePrice() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "-500000")).errors()).containsExactly(
                new CatalogImportErrorResponse(2, "Đơn giá (cặp)", "-500000",
                        "Price must be a positive whole VND amount, x or blank."));
    }

    @Test
    @DisplayName("UTC021 validate: price is text")
    void refusesATextPrice() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "abc")).errors()).containsExactly(
                new CatalogImportErrorResponse(2, "Đơn giá (cặp)", "abc",
                        "Price must be a positive whole VND amount, x or blank."));
    }

    @Test
    @DisplayName("UTC022 validate: price of 15 digits")
    void acceptsAPriceOfFifteenDigits() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "999999999999999")).errors()).isEmpty();
    }

    @Test
    @DisplayName("UTC023 validate: price of 16 digits")
    void refusesAPriceOfSixteenDigits() throws Exception {
        assertThat(validateRows(lensRow(PAIR, "1000000000000000")).errors()).containsExactly(
                new CatalogImportErrorResponse(2, "Đơn giá (cặp)", "1000000000000000",
                        "Price must be a positive whole VND amount, x or blank."));
    }

    // ---------- getHistory ----------

    @Test
    @DisplayName("UTC024 getHistory: two versions")
    void returnsTheImports() {
        User admin = User.builder().id(USER_ID).username("admin").build();
        LocalDateTime importedAt = LocalDateTime.of(2026, 11, 16, 10, 0);
        when(catalogImportRepository.findAllByImportTypeOrderByVersionNoDesc(CatalogImportType.LENS))
                .thenReturn(List.of(
                CatalogImport.builder().id(12L).versionNo(2).fileName("FILE-01.xlsx").rowCount(10).rowsChanged(10)
                        .current(true).importedBy(admin).importedAt(importedAt).build(),
                CatalogImport.builder().id(11L).versionNo(1).importedBy(admin).build()));

        List<CatalogImportHistoryResponse> history = service.getHistory();

        assertThat(history.get(0)).isEqualTo(new CatalogImportHistoryResponse(
                12L, 2, "FILE-01.xlsx", 10, 10, true, USER_ID, "admin", importedAt));
        assertThat(history.get(1).versionNo()).isEqualTo(1);
        assertThat(history.get(1).current()).isFalse();
    }

    // ---------- createTemplate ----------

    @Test
    @DisplayName("UTC025 createTemplate: download the template")
    void createsAFileWithTheColumns() throws Exception {
        byte[] template = service.createTemplate();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
            assertThat(workbook.getSheetName(0)).isEqualTo("TRA CỨU TRÒNG RX");
        }
        assertThat(new ExcelImporter().readHeader(new ByteArrayInputStream(template))).containsExactly(HEADERS);
    }

    @Test
    @DisplayName("UTC026 createTemplate: the file cannot be written")
    void reportsATemplateThatCannotBeWritten() throws Exception {
        try (var ignored = mockConstruction(XSSFWorkbook.class, withSettings().defaultAnswer(RETURNS_DEEP_STUBS),
                (workbook, context) -> doThrow(new IOException("disk"))
                        .when(workbook).write(any(OutputStream.class)))) {
            assertError(() -> service.createTemplate(), ErrorCode.EXCEL_PROCESSING_ERROR);
        }
    }

    // ---------- importCatalog ----------

    @Test
    @DisplayName("UTC027 importCatalog: a new lens, first import")
    void createsTheLenses() throws Exception {
        LensProduct lens = importedLens(LENS);

        assertThat(lens.getDaisyCode()).isEqualTo("L001");
        assertThat(lens.getNameDaisy()).isEqualTo("Lens 1");
        assertThat(lens.getLwCode()).isEqualTo("LW1");
        assertThat(lens.getBrand().getName()).isEqualTo("ZENOPTIC");
        assertThat(lens.getLensColor().getName()).isEqualTo("Grey");
        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getRetailPricePiece()).isEqualByComparingTo("260000");
        assertThat(lens.getStatus()).isEqualTo(LensProductStatus.ACTIVE);
        assertThat(lens.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(lens.getCatalogImport().getVersionNo()).isEqualTo(1);
        assertThat(lens.getCatalogImport().getImportType()).isEqualTo(CatalogImportType.LENS);
        assertThat(lens.getCatalogImport().isCurrent()).isTrue();
    }

    @Test
    @DisplayName("UTC028 importCatalog: an existing lens, after version 3")
    void updatesTheLensAndTheCurrentVersion() throws Exception {
        admin();
        CatalogImport old = CatalogImport.builder().id(11L).versionNo(3).current(true).build();
        when(catalogImportRepository.findTopByImportTypeOrderByVersionNoDesc(CatalogImportType.LENS))
                .thenReturn(Optional.of(old));
        when(catalogImportRepository.findByImportTypeAndCurrentTrue(CatalogImportType.LENS))
                .thenReturn(Optional.of(old));
        LensProduct lens = LensProduct.builder().id(5L).daisyCode("L001").nameDaisy("Old name").createdBy(9L).build();
        when(lensProductRepository.findByDaisyCodeIgnoreCase("L001")).thenReturn(Optional.of(lens));

        CatalogImportResultResponse result = service.importCatalog(
                excelFile("C:\\data\\FILE-01.xlsx", HEADERS, LENS), CatalogImportMode.CREATE_UPDATE, "New catalog");

        assertThat(result.versionNo()).isEqualTo(4);
        assertThat(result.fileName()).isEqualTo("FILE-01.xlsx");
        assertThat(result.rowCount()).isEqualTo(1);
        assertThat(old.isCurrent()).isFalse();
        assertThat(lens.getNameDaisy()).isEqualTo("Lens 1");
        assertThat(lens.getCreatedBy()).isEqualTo(9L);
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        verify(lensProductRepository).saveAllAndFlush(List.of(lens));
    }

    @Test
    @DisplayName("UTC029 importCatalog: the lens has no price")
    void hidesALensWithoutPrice() throws Exception {
        String[] row = lensRow(PAIR, "x");
        row[PIECE] = "";

        assertThat(importedLens(row).getStatus()).isEqualTo(LensProductStatus.HIDDEN);
    }

    @Test
    @DisplayName("UTC030 importCatalog: the lens has a piece price only")
    void sellsALensWithAPiecePrice() throws Exception {
        String[] row = lensRow(PAIR, "");
        row[LW_CODE] = "";
        row[COLOR] = "";

        LensProduct lens = importedLens(row);

        assertThat(lens.getStatus()).isEqualTo(LensProductStatus.ACTIVE);
        assertThat(lens.getRetailPricePiece()).isEqualByComparingTo("260000");
        assertThat(lens.getLwCode()).isNull();
        assertThat(lens.getLensColor()).isNull();
    }

    @Test
    @DisplayName("UTC031 importCatalog: one row has an error")
    void importsNothingWhenARowIsInvalid() throws Exception {
        String[] invalid = lensRow(COLOR, "Pink");
        invalid[CODE] = "L002";
        MockMultipartFile file = catalogFile(LENS, invalid);

        assertError(() -> service.importCatalog(file, CatalogImportMode.CREATE_UPDATE, "New catalog"),
                ErrorCode.CATALOG_IMPORT_HAS_ERRORS);
        verifyNoInteractions(catalogImportRepository);
        verify(lensProductRepository, never()).saveAllAndFlush(any());
    }

    @Test
    @DisplayName("UTC032 importCatalog: not signed in")
    void needsASignedInUserToImport() throws Exception {
        MockMultipartFile file = catalogFile(LENS);

        assertError(() -> service.importCatalog(file, CatalogImportMode.CREATE_UPDATE, "New catalog"),
                ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(catalogImportRepository);
    }

    @Test
    @DisplayName("UTC033 importCatalog: the account does not exist")
    void refusesAnUnknownAccount() throws Exception {
        signIn();
        MockMultipartFile file = catalogFile(LENS);

        assertError(() -> service.importCatalog(file, CatalogImportMode.CREATE_UPDATE, "New catalog"),
                ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(catalogImportRepository);
    }

    // ---------- fixtures ----------

    /** The valid lens row with one changed column. */
    private String[] lensRow(int column, String value) {
        String[] values = LENS.clone();
        values[column] = value;
        return values;
    }

    private MockMultipartFile excelFile(String name, String[] headers, String[]... rows) throws IOException {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Lenses");
            fill(sheet.createRow(0), headers);
            for (int i = 0; i < rows.length; i++) {
                fill(sheet.createRow(i + 1), rows[i]);
            }
            workbook.write(output);
            return new MockMultipartFile("file", name, null, output.toByteArray());
        }
    }

    private MockMultipartFile catalogFile(String[]... rows) throws IOException {
        return excelFile("FILE-01.xlsx", HEADERS, rows);
    }

    private void fill(Row row, String... values) {
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i]);
        }
    }

    private CatalogImportValidationResponse validateRows(String[]... rows) throws IOException {
        return service.validate(catalogFile(rows), CatalogImportMode.CREATE_UPDATE);
    }

    private void assertFileRefused(MultipartFile file, ErrorCode expected) {
        assertError(() -> service.validate(file, CatalogImportMode.CREATE_UPDATE), expected);
        verifyNoInteractions(lensProductRepository);
    }

    /** Imports the row and returns the saved lens. */
    private LensProduct importedLens(String[] row) throws IOException {
        admin();
        ArgumentCaptor<Iterable<LensProduct>> saved = ArgumentCaptor.captor();

        service.importCatalog(catalogFile(row), CatalogImportMode.CREATE_UPDATE, "New catalog");

        verify(lensProductRepository).saveAllAndFlush(saved.capture());
        return saved.getValue().iterator().next();
    }

    private void admin() {
        signIn();
        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(User.builder().id(USER_ID).username("admin").build()));
    }

    private void signIn() {
        UserPrincipal admin = UserPrincipal.builder().id(USER_ID).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }
}
