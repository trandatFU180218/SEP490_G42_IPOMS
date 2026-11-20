package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.CatalogImport;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.enums.CatalogImportType;
import vn.ipoms.exception.AppException;
import vn.ipoms.infrastructure.excel.BlankCatalogWorkbook;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.*;
import vn.ipoms.service.catalog.impl.BlankImportServiceImpl;
import vn.ipoms.security.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class BlankImportServiceImplTest {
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
