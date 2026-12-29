package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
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

import vn.ipoms.dto.response.catalog.BlankImportDetailResponse;
import vn.ipoms.dto.response.catalog.BlankImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportVersionResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.CatalogImport;
import vn.ipoms.entity.catalog.LensBlankConversion;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.enums.BlankType;
import vn.ipoms.entity.enums.CatalogImportType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.BlankCatalogWorkbook;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.*;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.BlankImportServiceImpl;
/** Unit tests of BlankImportServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class BlankImportServiceImplTest {

    private static final Long USER_ID = 5L;
    private static final String[] BLANK_HEADERS =
            {"Blank code", "Brand", "Index", "Material", "Base", "Dia", "ADD", "Type"};
    private static final String[] BLANK = {"B001", "ZENOPTIC", "1.60", "MR-8", "4.00", "70", "", "SV"};
    private static final String[] CONVERSION = {"L001", "B001"};

    @Mock CatalogImportRepository imports;
    @Mock BlankRepository blanks;
    @Mock LensBlankConversionRepository conversions;
    @Mock BrandRepository brands;
    @Mock LensMaterialRepository materials;
    @Mock RefractiveIndexRepository indices;
    @Mock LensProductRepository lenses;
    @Mock UserRepository users;
    @Spy BlankCatalogWorkbook workbook = new BlankCatalogWorkbook();

    @InjectMocks BlankImportServiceImpl service;

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- process ----------

    @Test
    @DisplayName("UTC001 process: preview of a valid file")
    void previewsAValidFile() throws Exception {
        catalog();

        BlankImportResultResponse result =
                service.process(workbookFile(List.<String[]>of(BLANK), List.<String[]>of(CONVERSION)), true);

        assertThat(result.dryRun()).isTrue();
        assertThat(result.added()).isEqualTo(2);
        assertThat(result.rejected()).isZero();
        assertThat(result.rows()).extracting(BlankImportResultResponse.Row::sheet, BlankImportResultResponse.Row::row,
                BlankImportResultResponse.Row::action).containsExactly(
                tuple("Blanks", 2, "ADD"), tuple("Conversion", 2, "ADD"));
        assertThat(result.lensesWithoutBlank()).extracting(BlankImportResultResponse.UnmappedLens::daisyCode)
                .containsExactly("L002");
        assertThat(result.version()).isNull();
        verifyNoInteractions(imports, blanks, conversions, users);
    }

    @Test
    @DisplayName("UTC002 process: import after version 3")
    void importsANewVersion() throws Exception {
        catalog();
        admin();
        CatalogImport old = version(1L, 3);
        when(imports.findTopByImportTypeOrderByVersionNoDesc(CatalogImportType.BLANK)).thenReturn(Optional.of(old));
        when(imports.findByImportTypeAndCurrentTrue(CatalogImportType.BLANK)).thenReturn(Optional.of(old));
        when(imports.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        ArgumentCaptor<Iterable<Blank>> savedBlanks = ArgumentCaptor.captor();
        ArgumentCaptor<Iterable<LensBlankConversion>> savedConversions = ArgumentCaptor.captor();

        BlankImportResultResponse result =
                service.process(workbookFile(List.<String[]>of(BLANK), List.<String[]>of(CONVERSION)), false);

        assertThat(result.version().versionNo()).isEqualTo(4);
        assertThat(result.version().rowCount()).isEqualTo(2);
        assertThat(result.version().isCurrent()).isTrue();
        assertThat(result.version().importedBy()).isEqualTo("admin");
        assertThat(old.isCurrent()).isFalse();
        verify(blanks).saveAll(savedBlanks.capture());
        verify(conversions).saveAll(savedConversions.capture());
        Blank blank = savedBlanks.getValue().iterator().next();
        assertThat(blank.getBlankCode()).isEqualTo("B001");
        assertThat(blank.getBase()).isEqualByComparingTo("4.00");
        assertThat(blank.getDia()).isEqualTo(70);
        assertThat(blank.getAddPower()).isNull();
        assertThat(blank.getBlankType()).isEqualTo(BlankType.SV);
        assertThat(blank.getCatalogImport().getVersionNo()).isEqualTo(4);
        LensBlankConversion conversion = savedConversions.getValue().iterator().next();
        assertThat(conversion.getBlank()).isSameAs(blank);
        assertThat(conversion.getLensProduct().getDaisyCode()).isEqualTo("L001");
    }

    @Test
    @DisplayName("UTC003 process: first import")
    void startsWithVersionOne() throws Exception {
        catalog();
        admin();
        when(imports.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.process(workbookFile(List.<String[]>of(BLANK), List.of()), false).version().versionNo())
                .isEqualTo(1);
        verify(conversions, never()).saveAll(any());
    }

    @Test
    @DisplayName("UTC004 process: import of a file with errors")
    void refusesAFileWithErrors() throws Exception {
        catalog();
        MockMultipartFile file = workbookFile(List.<String[]>of(BLANK),
                List.of(new String[] {"L999", "B001"}, new String[] {"L001", "B999"}));

        assertError(() -> service.process(file, false), ErrorCode.CATALOG_IMPORT_HAS_ERRORS);
        verifyNoInteractions(imports, blanks, conversions, users);
    }

    @Test
    @DisplayName("UTC005 process: import without a signed-in user")
    void needsASignedInUserToImport() throws Exception {
        catalog();
        MockMultipartFile file = workbookFile(List.<String[]>of(BLANK), List.of());

        assertError(() -> service.process(file, false), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(imports, blanks, conversions);
    }

    @Test
    @DisplayName("UTC006 process: no blank row")
    void refusesAFileWithoutBlank() throws Exception {
        MockMultipartFile file = workbookFile(List.of(), List.of());

        assertError(() -> service.process(file, true), ErrorCode.CATALOG_IMPORT_HAS_ERRORS);
        verifyNoInteractions(brands, lenses);
    }

    @Test
    @DisplayName("UTC007 process: a sheet is missing")
    void refusesAFileWithoutConversionSheet() throws Exception {
        MockMultipartFile file = workbookFile("FILE-05.xlsx", List.<String[]>of(BLANK), List.of(),
                xlsx -> xlsx.removeSheetAt(1));

        assertError(() -> service.process(file, true), ErrorCode.EXCEL_PROCESSING_ERROR);
    }

    @Test
    @DisplayName("UTC008 process: a cell has a formula")
    void refusesFormulas() throws Exception {
        catalog();
        MockMultipartFile file = workbookFile("FILE-05.xlsx", List.<String[]>of(BLANK), List.<String[]>of(CONVERSION),
                xlsx -> {
                    xlsx.getSheet("Blanks").getRow(1).getCell(4).setCellFormula("2+2");
                    xlsx.getSheet("Conversion").getRow(1).getCell(0).setCellFormula("\"L001\"");
                });

        BlankImportResultResponse result = service.process(file, true);

        assertThat(result.rejected()).isEqualTo(2);
        assertThat(result.rows()).allSatisfy(row ->
                assertThat(row.errors()).contains("Use values instead of formulas."));
    }

    @Test
    @DisplayName("UTC009 process: blank code is empty")
    void refusesAnEmptyBlankCode() throws Exception {
        assertThat(blankErrors(blankRow(0, ""))).containsExactly(
                "Blank code must contain 1–30 characters.");
    }

    @Test
    @DisplayName("UTC010 process: blank code of 30 characters")
    void acceptsABlankCodeOfThirtyCharacters() throws Exception {
        assertThat(blankErrors(blankRow(0, "B".repeat(30)))).isEmpty();
    }

    @Test
    @DisplayName("UTC011 process: blank code of 31 characters")
    void refusesABlankCodeOfThirtyOneCharacters() throws Exception {
        assertThat(blankErrors(blankRow(0, "B".repeat(31)))).containsExactly(
                "Blank code must contain 1–30 characters.");
    }

    @Test
    @DisplayName("UTC012 process: the same blank code twice")
    void refusesADuplicateBlankCode() throws Exception {
        catalog();

        BlankImportResultResponse result =
                service.process(workbookFile(List.of(BLANK, blankRow(0, "b001")), List.of()), true);

        assertThat(result.rejected()).isEqualTo(1);
        assertThat(result.rows().get(1).errors()).containsExactly("Duplicate blank code.");
    }

    @Test
    @DisplayName("UTC013 process: brand is unknown")
    void refusesAnUnknownBrand() throws Exception {
        assertThat(blankErrors(blankRow(1, "OTHER"))).containsExactly(
                "Brand must match an existing catalog value.");
    }

    @Test
    @DisplayName("UTC014 process: material is unknown")
    void refusesAnUnknownMaterial() throws Exception {
        assertThat(blankErrors(blankRow(3, "OTHER"))).containsExactly(
                "Material must match an existing catalog value.");
    }

    @Test
    @DisplayName("UTC015 process: index is not a number")
    void refusesAnIndexThatIsNotANumber() throws Exception {
        assertThat(blankErrors(blankRow(2, "x"))).containsExactly(
                "Index must match exactly one existing catalog value.");
    }

    @Test
    @DisplayName("UTC016 process: two catalog values have the index")
    void refusesAnAmbiguousIndex() throws Exception {
        assertThat(blankErrors(blankRow(2, "1.67"))).containsExactly(
                "Index must match exactly one existing catalog value.");
    }

    @Test
    @DisplayName("UTC017 process: base is not a number")
    void refusesABaseThatIsNotANumber() throws Exception {
        assertThat(blankErrors(blankRow(4, "x"))).containsExactly(
                "Base must be a valid decimal.");
    }

    @Test
    @DisplayName("UTC018 process: base with 3 decimals")
    void refusesABaseWithThreeDecimals() throws Exception {
        assertThat(blankErrors(blankRow(4, "4.125"))).containsExactly(
                "Base must be a valid decimal.");
    }

    @Test
    @DisplayName("UTC019 process: base = 99.99")
    void acceptsTheLargestBase() throws Exception {
        assertThat(blankErrors(blankRow(4, "99.99"))).isEmpty();
    }

    @Test
    @DisplayName("UTC020 process: base = 100")
    void refusesABaseOfOneHundred() throws Exception {
        assertThat(blankErrors(blankRow(4, "100"))).containsExactly(
                "Base must be a valid decimal.");
    }

    @Test
    @DisplayName("UTC021 process: diameter = 0")
    void refusesAZeroDiameter() throws Exception {
        assertThat(blankErrors(blankRow(5, "0"))).containsExactly(
                "Dia must be a positive integer in millimeters.");
    }

    @Test
    @DisplayName("UTC022 process: diameter = 1")
    void acceptsTheSmallestDiameter() throws Exception {
        assertThat(blankErrors(blankRow(5, "1"))).isEmpty();
    }

    @Test
    @DisplayName("UTC023 process: diameter = 32767")
    void acceptsTheLargestDiameter() throws Exception {
        assertThat(blankErrors(blankRow(5, "32767"))).isEmpty();
    }

    @Test
    @DisplayName("UTC024 process: diameter = 32768")
    void refusesADiameterThatDoesNotFit() throws Exception {
        assertThat(blankErrors(blankRow(5, "32768"))).containsExactly(
                "Dia must be a positive integer in millimeters.");
    }

    @Test
    @DisplayName("UTC025 process: diameter = 70.5")
    void refusesADecimalDiameter() throws Exception {
        assertThat(blankErrors(blankRow(5, "70.5"))).containsExactly(
                "Dia must be a positive integer in millimeters.");
    }

    @Test
    @DisplayName("UTC026 process: diameter is not a number")
    void refusesADiameterThatIsNotANumber() throws Exception {
        assertThat(blankErrors(blankRow(5, "x"))).containsExactly(
                "Dia must be a positive integer in millimeters.");
    }

    @Test
    @DisplayName("UTC027 process: ADD is not a number")
    void refusesAnAddThatIsNotANumber() throws Exception {
        assertThat(blankErrors(blankRow(6, "x"))).containsExactly(
                "ADD must be a valid decimal and is required for FT, RT and PAL.");
    }

    @Test
    @DisplayName("UTC028 process: PAL blank without ADD")
    void needsAnAddForAProgressiveBlank() throws Exception {
        assertThat(blankErrors(blankRow(7, "PAL"))).containsExactly(
                "ADD must be a valid decimal and is required for FT, RT and PAL.");
    }

    @Test
    @DisplayName("UTC029 process: PAL blank with ADD")
    void acceptsAProgressiveBlankWithAdd() throws Exception {
        String[] row = blankRow(6, "2.00");
        row[7] = "pal";

        assertThat(blankErrors(row)).isEmpty();
    }

    @Test
    @DisplayName("UTC030 process: type is unknown")
    void refusesAnUnknownType() throws Exception {
        assertThat(blankErrors(blankRow(7, "XX"))).containsExactly(
                "Type must be SV, FT, RT or PAL.");
    }

    @Test
    @DisplayName("UTC031 process: conversion with an unknown lens and an unknown blank")
    void refusesAConversionWithoutLensAndBlank() throws Exception {
        catalog();

        BlankImportResultResponse result = service.process(
                workbookFile(List.<String[]>of(BLANK), List.<String[]>of(new String[] {"L999", "B999"})), true);

        assertThat(result.rows().get(1).errors()).containsExactly(
                "Daisy code does not exist in the finished lens catalog.",
                "Blank code does not reference a valid row in Blanks.");
    }

    @Test
    @DisplayName("UTC032 process: the same conversion twice")
    void refusesADuplicateConversion() throws Exception {
        catalog();

        BlankImportResultResponse result =
                service.process(workbookFile(List.<String[]>of(BLANK), List.of(CONVERSION, CONVERSION)), true);

        assertThat(result.rejected()).isEqualTo(1);
        assertThat(result.rows().get(2).errors()).containsExactly("Duplicate conversion.");
    }

    @Test
    @DisplayName("UTC033 process: file without name")
    void usesADefaultFileName() throws Exception {
        catalog();
        MockMultipartFile content = workbookFile(List.<String[]>of(BLANK), List.of());
        MultipartFile file = mock(MultipartFile.class);
        when(file.getInputStream()).thenReturn(content.getInputStream());

        assertThat(service.process(file, true).fileName()).isEqualTo("FILE-05.xlsx");
    }

    @Test
    @DisplayName("UTC034 process: file name with a Windows folder")
    void removesTheFolderOfTheFileName() throws Exception {
        assertThat(previewNamed("C:\\data\\blanks.xlsx").fileName()).isEqualTo("blanks.xlsx");
    }

    @Test
    @DisplayName("UTC035 process: file name of 255 characters")
    void acceptsAFileNameOf255Characters() throws Exception {
        assertThat(previewNamed("a".repeat(255)).fileName()).hasSize(255);
    }

    @Test
    @DisplayName("UTC036 process: file name of 256 characters")
    void refusesAFileNameOf256Characters() throws Exception {
        assertError(() -> previewNamed("a".repeat(256)), ErrorCode.EXCEL_PROCESSING_ERROR);
    }

    @Test
    @DisplayName("UTC037 process: file name is only a folder")
    void refusesAFileNameThatIsAFolder() throws Exception {
        assertError(() -> previewNamed("data/"), ErrorCode.EXCEL_PROCESSING_ERROR);
    }

    // ---------- getHistory ----------

    @Test
    @DisplayName("UTC038 getHistory: two versions")
    void returnsTheVersions() {
        when(imports.findAllByImportTypeOrderByVersionNoDesc(CatalogImportType.BLANK))
                .thenReturn(List.of(version(2L, 4), version(1L, 3)));
        when(blanks.countByCatalogImportId(any())).thenReturn(1L);
        when(conversions.countByCatalogImportId(any())).thenReturn(2L);

        List<CatalogImportVersionResponse> history = service.getHistory();

        assertThat(history).extracting(CatalogImportVersionResponse::versionNo).containsExactly(4, 3);
        assertThat(history.get(0).importedBy()).isEqualTo("admin");
        assertThat(history.get(0).blankCount()).isEqualTo(1);
        assertThat(history.get(0).conversionCount()).isEqualTo(2);
    }

    // ---------- getDetail ----------

    @Test
    @DisplayName("UTC039 getDetail: version with a blank and a conversion")
    void returnsTheRowsOfAVersion() {
        when(imports.findByIdAndImportType(2L, CatalogImportType.BLANK)).thenReturn(Optional.of(version(2L, 4)));
        Blank blank = Blank.builder().id(9L).blankCode("B001").brand(new Brand(1L, "ZENOPTIC"))
                .refractiveIndex(index("1.60")).lensMaterial(LensMaterial.builder().name("MR-8").build())
                .base(new BigDecimal("4.00")).dia(70).blankType(BlankType.SV).build();
        when(blanks.findByCatalogImportIdOrderByBlankCodeAsc(2L)).thenReturn(List.of(blank));
        when(conversions.findByCatalogImportIdOrderByLensProductDaisyCodeAsc(2L)).thenReturn(List.of(
                LensBlankConversion.builder().lensProduct(lens(1L, 1, null)).blank(blank).build()));

        BlankImportDetailResponse detail = service.getDetail(2L);

        assertThat(detail.versionNo()).isEqualTo(4);
        assertThat(detail.blankCount()).isEqualTo(1);
        assertThat(detail.conversionCount()).isEqualTo(1);
        assertThat(detail.blanks()).containsExactly(new BlankImportDetailResponse.BlankRow(9L, "B001", "ZENOPTIC",
                new BigDecimal("1.60"), "MR-8", new BigDecimal("4.00"), 70, null, BlankType.SV));
        assertThat(detail.conversions())
                .containsExactly(new BlankImportDetailResponse.ConversionRow("L001", "Lens 1", "B001"));
    }

    @Test
    @DisplayName("UTC040 getDetail: version does not exist")
    void refusesAnUnknownVersion() {
        assertError(() -> service.getDetail(99L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- fixtures ----------

    /** Lens L001 and lens L002 have a price; lens L003 has none. */
    private void catalog() {
        when(brands.findAll()).thenReturn(List.of(new Brand(1L, "ZENOPTIC"), new Brand(2L, "zenoptic ")));
        when(materials.findAll()).thenReturn(List.of(LensMaterial.builder().id(1L).name("MR-8").build(),
                LensMaterial.builder().id(2L).name("mr-8").build()));
        when(indices.findAll()).thenReturn(List.of(index("1.60"), index("1.67"), index("1.67")));
        when(lenses.findAll()).thenReturn(List.of(lens(3L, null, null), lens(2L, null, 1), lens(1L, 1, null),
                LensProduct.builder().id(4L).daisyCode("l001").build()));
    }

    private RefractiveIndex index(String value) {
        return RefractiveIndex.builder().name(value).indexValue(new BigDecimal(value)).build();
    }

    private LensProduct lens(Long id, Integer pair, Integer piece) {
        return LensProduct.builder().id(id).daisyCode("L00" + id).nameDaisy("Lens " + id)
                .retailPricePair(pair == null ? null : BigDecimal.valueOf(pair))
                .retailPricePiece(piece == null ? null : BigDecimal.valueOf(piece)).build();
    }

    /** The valid blank row with one changed column. */
    private String[] blankRow(int column, String value) {
        String[] values = BLANK.clone();
        values[column] = value;
        return values;
    }

    private MockMultipartFile workbookFile(List<String[]> blankRows, List<String[]> conversionRows) throws Exception {
        return workbookFile("FILE-05.xlsx", blankRows, conversionRows, sheets -> { });
    }

    private MockMultipartFile workbookFile(String name, List<String[]> blankRows, List<String[]> conversionRows,
                                           Consumer<XSSFWorkbook> change) throws Exception {
        try (var xlsx = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            fill(xlsx, "Blanks", BLANK_HEADERS, blankRows);
            fill(xlsx, "Conversion", new String[] {"Daisy code", "Blank code"}, conversionRows);
            change.accept(xlsx);
            xlsx.write(bytes);
            return new MockMultipartFile("files", name, "application/octet-stream", bytes.toByteArray());
        }
    }

    private void fill(XSSFWorkbook xlsx, String name, String[] headers, List<String[]> rows) {
        var sheet = xlsx.createSheet(name);
        row(sheet.createRow(0), headers);
        for (int i = 0; i < rows.size(); i++) {
            row(sheet.createRow(i + 1), rows.get(i));
        }
    }

    /** Errors of the only blank row of the file. */
    private List<String> blankErrors(String... row) throws Exception {
        catalog();
        BlankImportResultResponse result = service.process(workbookFile(List.<String[]>of(row), List.of()), true);
        assertThat(result.rows()).hasSize(1);
        assertThat(result.rejected()).isEqualTo(result.rows().get(0).errors().isEmpty() ? 0 : 1);
        return result.rows().get(0).errors();
    }

    private void signIn() {
        UserPrincipal admin = UserPrincipal.builder().id(USER_ID).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    private void admin() {
        signIn();
        when(users.findById(USER_ID)).thenReturn(Optional.of(User.builder().id(USER_ID).username("admin").build()));
    }

    private CatalogImport version(Long id, int versionNo) {
        return CatalogImport.builder().id(id).importType(CatalogImportType.BLANK).versionNo(versionNo)
                .fileName("FILE-05.xlsx").rowCount(2).rowsChanged(2).current(true)
                .importedBy(User.builder().id(USER_ID).username("admin").build())
                .importedAt(LocalDateTime.of(2026, 11, 16, 10, 0)).build();
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    private BlankImportResultResponse previewNamed(String fileName) throws Exception {
        catalog();
        return service.process(workbookFile(fileName, List.<String[]>of(BLANK), List.of(), xlsx -> { }), true);
    }

    // ---------- regression tests without a sheet case ----------

    @Test
    void previewIdentifiesReorderedHeadersAndReportsPricedLensesWithoutBlank() throws Exception {
        lookups();
        var preview = service.process(file("B001"), true);
        assertThat(preview.rejected()).isZero();
        assertThat(preview.rows()).extracting(row -> row.code()).containsExactly("B001", "L001");
        assertThat(preview.version()).isNull();
        assertThat(preview.lensesWithoutBlank()).extracting(row -> row.daisyCode()).containsExactly("L002");
        verifyNoInteractions(imports, blanks, conversions, users);
    }

    @Test
    void importCreatesANewVersionAndRetainsThePreviousVersion() throws Exception {
        lookups();
        var old = CatalogImport.builder().id(1L).versionNo(3).current(true).build();
        when(imports.findTopByImportTypeOrderByVersionNoDesc(CatalogImportType.BLANK)).thenReturn(Optional.of(old));
        when(imports.findByImportTypeAndCurrentTrue(CatalogImportType.BLANK)).thenReturn(Optional.of(old));
        when(imports.saveAndFlush(any())).thenAnswer(call -> {
            CatalogImport source = call.getArgument(0);
            if (source.getId() == null) source.setId(2L);
            return source;
        });
        when(users.findById(5L)).thenReturn(Optional.of(User.builder().id(5L).username("admin").build()));
        when(blanks.countByCatalogImportId(2L)).thenReturn(1L);
        when(conversions.countByCatalogImportId(2L)).thenReturn(1L);
        var principal = UserPrincipal.builder().id(5L).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        try {
            var result = service.process(file("B001"), false);
            assertThat(old.isCurrent()).isFalse();
            assertThat(result.version().versionNo()).isEqualTo(4);
            assertThat(result.version().blankCount()).isEqualTo(1L);
            assertThat(result.version().conversionCount()).isEqualTo(1L);
            verify(blanks).saveAll(any());
            verify(conversions).saveAll(any());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void invalidConversionRejectsWholeImportBeforeWritingVersion() throws Exception {
        lookups();
        var file = file("MISSING");
        assertThat(service.process(file, true).rejected()).isOne();
        assertThatThrownBy(() -> service.process(file, false)).isInstanceOf(AppException.class);
        verifyNoInteractions(imports, blanks, conversions, users);
    }

    private void lookups() {
        when(brands.findAll()).thenReturn(List.of(Brand.builder().name("ZENOPTIC").build()));
        when(materials.findAll()).thenReturn(List.of(LensMaterial.builder().name("MR-8").build()));
        when(indices.findAll()).thenReturn(List.of(RefractiveIndex.builder().indexValue(new BigDecimal("1.60")).build()));
        when(lenses.findAll()).thenReturn(List.of(
                LensProduct.builder().id(1L).daisyCode("L001").nameDaisy("Lens 1").retailPricePair(BigDecimal.TEN).build(),
                LensProduct.builder().id(2L).daisyCode("L002").nameDaisy("Lens 2").retailPricePair(BigDecimal.TEN).build()));
    }

    private MockMultipartFile file(String conversionBlank) throws Exception {
        try (var xlsx = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            var blankSheet = xlsx.createSheet("Blanks");
            row(blankSheet.createRow(0), "Type", "Blank code", "Brand", "Material", "Index", "Base", "Dia (mm)", "ADD");
            row(blankSheet.createRow(1), "SV", "B001", "ZENOPTIC", "MR-8", "1.60", "4.00", "70", "");
            var conversionSheet = xlsx.createSheet("Conversion");
            row(conversionSheet.createRow(0), "Blank code", "Daisy code");
            row(conversionSheet.createRow(1), conversionBlank, "L001");
            xlsx.write(bytes);
            return new MockMultipartFile("files", "FILE-05.xlsx", "application/octet-stream", bytes.toByteArray());
        }
    }

    private void row(org.apache.poi.ss.usermodel.Row row, String... values) {
        for (int i = 0; i < values.length; i++) row.createCell(i).setCellValue(values[i]);
    }
}
