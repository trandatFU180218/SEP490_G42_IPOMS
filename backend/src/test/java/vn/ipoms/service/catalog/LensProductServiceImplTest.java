package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.LensProductFilter;
import vn.ipoms.dto.request.catalog.SaveLensProductRequest;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.ColorFeature;
import vn.ipoms.entity.catalog.LensColor;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.VisionZone;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.mapper.catalog.LensProductMapper;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.catalog.ColorFeatureRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensColorRepository;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensMaterialRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.VisionZoneRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.LensProductServiceImpl;

/** Unit tests of LensProductServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class LensProductServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final Long LENS_ID = 5L;
    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20);

    @Mock private LensProductRepository lensProductRepository;
    @Spy private LensProductMapper mapper = Mappers.getMapper(LensProductMapper.class);
    @Mock private BrandRepository brandRepository;
    @Mock private LensTypeRepository lensTypeRepository;
    @Mock private LensDesignRepository lensDesignRepository;
    @Mock private VisionZoneRepository visionZoneRepository;
    @Mock private RefractiveIndexRepository refractiveIndexRepository;
    @Mock private LensMaterialRepository lensMaterialRepository;
    @Mock private CoatingRepository coatingRepository;
    @Mock private LensColorRepository lensColorRepository;
    @Mock private ColorFeatureRepository colorFeatureRepository;
    @Mock private LensBlankConversionRepository conversionRepository;

    @InjectMocks private LensProductServiceImpl service;

    @BeforeEach
    void setUp() {
        signIn();
        lenient().when(lensProductRepository.saveAndFlush(any(LensProduct.class)))
                .thenAnswer(call -> call.getArgument(0));
        lenient().when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(2L);
        lenient().when(brandRepository.findById(1L)).thenReturn(Optional.of(new Brand(1L, "ZENOPTIC")));
        lenient().when(lensTypeRepository.findById(1L))
                .thenReturn(Optional.of(new LensType(1L, "SV", "Single vision")));
        lenient().when(lensDesignRepository.findById(1L)).thenReturn(Optional.of(LensDesign.builder().id(1L).build()));
        lenient().when(visionZoneRepository.findById(1L)).thenReturn(Optional.of(VisionZone.builder().id(1L).build()));
        lenient().when(refractiveIndexRepository.findById(1L))
                .thenReturn(Optional.of(RefractiveIndex.builder().id(1L).name("1.60").build()));
        lenient().when(lensMaterialRepository.findById(1L))
                .thenReturn(Optional.of(LensMaterial.builder().id(1L).build()));
        lenient().when(coatingRepository.findById(1L)).thenReturn(Optional.of(Coating.builder().id(1L).build()));
    }

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- getLensProducts ----------

    @Test
    @DisplayName("UTC001 getLensProducts: lens with price and blank")
    void returnsTheLensesOnSale() {
        when(lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE))
                .thenReturn(List.of(lens(LensProductStatus.ACTIVE, 500_000, 260_000)));

        List<LensProductResponse> lenses = service.getLensProducts();

        assertThat(lenses).hasSize(1);
        assertThat(lenses.get(0).getDaisyCode()).isEqualTo("L001");
        assertThat(lenses.get(0).getBlankCount()).isEqualTo(2);
        assertThat(lenses.get(0).getAvailability()).isEqualTo("AVAILABLE");
        assertThat(lenses.get(0).getUnavailableReasons()).isEmpty();
    }

    // ---------- getAdminLensProducts ----------

    @Test
    @DisplayName("UTC002 getAdminLensProducts: hidden lens without price and blank")
    void showsEveryReason() {
        when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(0L);
        searchResult(lens(LensProductStatus.HIDDEN, null, null));

        PageResponse<LensProductResponse> page =
                service.getAdminLensProducts("L0", LensProductStatus.HIDDEN, FIRST_PAGE);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).getAvailability()).isEqualTo("UNAVAILABLE");
        assertThat(page.content().get(0).getUnavailableReasons()).containsExactly("NOT_ACTIVE", "NO_PRICE", "NO_BLANK");
    }

    @Test
    @DisplayName("UTC003 getAdminLensProducts: lens with a piece price only")
    void countsAPiecePriceAsAPrice() {
        searchResult(lens(LensProductStatus.ACTIVE, null, 260_000));

        assertThat(service.getAdminLensProducts(null, null, FIRST_PAGE).content())
                .extracting(LensProductResponse::getAvailability).containsExactly("AVAILABLE");
    }

    // ---------- search ----------

    @Test
    @DisplayName("UTC004 search: no availability filter")
    void returnsEveryLensOfThePage() {
        LensProduct hidden = lens(LensProductStatus.HIDDEN, null, null);
        searchResult(lens(LensProductStatus.ACTIVE, 500_000, null), hidden);

        PageResponse<LensProductResponse> page = service.search(new LensProductFilter(), FIRST_PAGE);

        assertThat(page.content()).hasSize(2);
        assertThat(page.totalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("UTC005 search: availability = available")
    void keepsTheAvailableLenses() {
        searchResult(lens(LensProductStatus.ACTIVE, 500_000, null), lens(LensProductStatus.HIDDEN, null, null));

        assertThat(service.search(availability("available"), FIRST_PAGE).content())
                .extracting(LensProductResponse::getStatus).containsExactly(LensProductStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC006 search: availability = UNAVAILABLE without match")
    void returnsAnEmptyPage() {
        searchResult(lens(LensProductStatus.ACTIVE, 500_000, null));

        assertThat(service.search(availability("UNAVAILABLE"), FIRST_PAGE).content()).isEmpty();
    }

    // ---------- create ----------

    @Test
    @DisplayName("UTC007 create: lens with both prices")
    void createsALensOnSale() {
        SaveLensProductRequest request = request(500_000, 260_000);
        request.setLwCode(" LW1 ");

        LensProductResponse response = service.create(request);

        ArgumentCaptor<LensProduct> saved = ArgumentCaptor.forClass(LensProduct.class);
        verify(lensProductRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getDaisyCode()).isEqualTo("L001");
        assertThat(saved.getValue().getNameDaisy()).isEqualTo("New lens");
        assertThat(saved.getValue().getLwCode()).isEqualTo("LW1");
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getCatalogImport()).isNull();
        assertThat(saved.getValue().getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(response.getBrandName()).isEqualTo("ZENOPTIC");
        assertThat(response.getStatus()).isEqualTo(LensProductStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC008 create: lens with a color and a color feature")
    void savesTheColorAndTheFeature() {
        when(lensColorRepository.findById(6L)).thenReturn(Optional.of(LensColor.builder().id(6L).name("Grey").build()));
        when(colorFeatureRepository.findById(7L))
                .thenReturn(Optional.of(ColorFeature.builder().id(7L).name("Photochromic").build()));
        SaveLensProductRequest request = request(500_000, 260_000);
        request.setLensColorId(6L);
        request.setColorFeatureId(7L);
        request.setLwCode("  ");

        LensProductResponse response = service.create(request);

        assertThat(response.getLensColorName()).isEqualTo("Grey");
        assertThat(response.getColorFeatureName()).isEqualTo("Photochromic");
        assertThat(response.getLwCode()).isNull();
    }

    @Test
    @DisplayName("UTC009 create: lens without price")
    void hidesALensWithoutPrice() {
        assertThat(service.create(request(null, null)).getStatus()).isEqualTo(LensProductStatus.HIDDEN);
    }

    @Test
    @DisplayName("UTC010 create: lens with a piece price only")
    void sellsALensWithAPiecePrice() {
        assertThat(service.create(request(null, 260_000)).getStatus()).isEqualTo(LensProductStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC011 create: status = INACTIVE is sent")
    void keepsTheRequestedStatus() {
        SaveLensProductRequest request = request(500_000, 260_000);
        request.setStatus(LensProductStatus.INACTIVE);

        assertThat(service.create(request).getStatus()).isEqualTo(LensProductStatus.INACTIVE);
    }

    @Test
    @DisplayName("UTC012 create: the code is already used")
    void refusesADuplicateCode() {
        when(lensProductRepository.existsByDaisyCodeIgnoreCase("L001")).thenReturn(true);

        assertError(() -> service.create(request(500_000, 260_000)), ErrorCode.DUPLICATE_RESOURCE);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC013 create: brand does not exist")
    void refusesAnUnknownBrand() {
        assertUnknownReference(request -> request.setBrandId(99L));
    }

    @Test
    @DisplayName("UTC014 create: lens type does not exist")
    void refusesAnUnknownLensType() {
        assertUnknownReference(request -> request.setLensTypeId(99L));
    }

    @Test
    @DisplayName("UTC015 create: design does not exist")
    void refusesAnUnknownLensDesign() {
        assertUnknownReference(request -> request.setLensDesignId(99L));
    }

    @Test
    @DisplayName("UTC016 create: vision zone does not exist")
    void refusesAnUnknownVisionZone() {
        assertUnknownReference(request -> request.setVisionZoneId(99L));
    }

    @Test
    @DisplayName("UTC017 create: index does not exist")
    void refusesAnUnknownRefractiveIndex() {
        assertUnknownReference(request -> request.setRefractiveIndexId(99L));
    }

    @Test
    @DisplayName("UTC018 create: material does not exist")
    void refusesAnUnknownLensMaterial() {
        assertUnknownReference(request -> request.setLensMaterialId(99L));
    }

    @Test
    @DisplayName("UTC019 create: coating does not exist")
    void refusesAnUnknownCoating() {
        assertUnknownReference(request -> request.setCoatingId(99L));
    }

    @Test
    @DisplayName("UTC020 create: color does not exist")
    void refusesAnUnknownLensColor() {
        assertUnknownReference(request -> request.setLensColorId(99L));
    }

    @Test
    @DisplayName("UTC021 create: color feature does not exist")
    void refusesAnUnknownColorFeature() {
        assertUnknownReference(request -> request.setColorFeatureId(99L));
    }

    // ---------- update ----------

    @Test
    @DisplayName("UTC022 update: hidden lens gets a price")
    void sellsAHiddenLensAgain() {
        LensProduct lens = existing(LensProductStatus.HIDDEN, null, null);

        LensProductResponse response = service.update(LENS_ID, request(500_000, 260_000));

        assertThat(lens.getNameDaisy()).isEqualTo("New lens");
        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(response.getStatus()).isEqualTo(LensProductStatus.ACTIVE);
        assertThat(response.getAvailability()).isEqualTo("AVAILABLE");
        verify(lensProductRepository).saveAndFlush(lens);
    }

    @Test
    @DisplayName("UTC023 update: inactive lens, status is not sent")
    void keepsAnInactiveLensInactive() {
        existing(LensProductStatus.INACTIVE, 500_000, 260_000);

        assertThat(service.update(LENS_ID, request(500_000, 260_000)).getStatus())
                .isEqualTo(LensProductStatus.INACTIVE);
    }

    @Test
    @DisplayName("UTC024 update: version = null")
    void refusesAMissingVersion() {
        existing(LensProductStatus.ACTIVE, 500_000, 260_000);
        SaveLensProductRequest request = request(500_000, 260_000);
        request.setVersion(null);

        assertError(() -> service.update(LENS_ID, request), ErrorCode.STALE_DATA);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC025 update: outdated version")
    void refusesAnOldVersion() {
        existing(LensProductStatus.ACTIVE, 500_000, 260_000);
        SaveLensProductRequest request = request(500_000, 260_000);
        request.setVersion(2);

        assertError(() -> service.update(LENS_ID, request), ErrorCode.STALE_DATA);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC026 update: another lens has the code")
    void refusesTheCodeOfAnotherLens() {
        existing(LensProductStatus.ACTIVE, 500_000, 260_000);
        when(lensProductRepository.existsByDaisyCodeIgnoreCaseAndIdNot("L001", LENS_ID)).thenReturn(true);

        assertError(() -> service.update(LENS_ID, request(500_000, 260_000)), ErrorCode.DUPLICATE_RESOURCE);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC027 update: lens does not exist")
    void refusesToUpdateAnUnknownLens() {
        assertError(() -> service.update(99L, request(500_000, 260_000)), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- activate ----------

    @Test
    @DisplayName("UTC028 activate: inactive lens")
    void activatesTheLens() {
        LensProduct lens = existing(LensProductStatus.INACTIVE, 500_000, 260_000);

        assertThat(service.activate(LENS_ID, 3, "On sale again").getStatus()).isEqualTo(LensProductStatus.ACTIVE);
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        verify(lensProductRepository).saveAndFlush(lens);
    }

    @Test
    @DisplayName("UTC029 activate: outdated version")
    void refusesToActivateAnOldVersion() {
        LensProduct lens = existing(LensProductStatus.INACTIVE, 500_000, 260_000);

        assertError(() -> service.activate(LENS_ID, 2, "On sale again"), ErrorCode.STALE_DATA);
        assertThat(lens.getStatus()).isEqualTo(LensProductStatus.INACTIVE);
    }

    @Test
    @DisplayName("UTC030 activate: lens does not exist")
    void refusesToActivateAnUnknownLens() {
        assertError(() -> service.activate(99L, 3, "On sale again"), ErrorCode.RESOURCE_NOT_FOUND);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    // ---------- deactivate ----------

    @Test
    @DisplayName("UTC031 deactivate: active lens")
    void deactivatesTheLens() {
        LensProduct lens = existing(LensProductStatus.ACTIVE, 500_000, 260_000);

        LensProductResponse response = service.deactivate(LENS_ID, 3, "No longer sold");

        assertThat(response.getStatus()).isEqualTo(LensProductStatus.INACTIVE);
        assertThat(response.getUnavailableReasons()).containsExactly("NOT_ACTIVE");
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        verify(lensProductRepository).saveAndFlush(lens);
    }

    @Test
    @DisplayName("UTC032 deactivate: outdated version")
    void refusesToDeactivateAnOldVersion() {
        LensProduct lens = existing(LensProductStatus.ACTIVE, 500_000, 260_000);

        assertError(() -> service.deactivate(LENS_ID, 2, "No longer sold"), ErrorCode.STALE_DATA);
        assertThat(lens.getStatus()).isEqualTo(LensProductStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC033 deactivate: lens does not exist")
    void refusesToDeactivateAnUnknownLens() {
        assertError(() -> service.deactivate(99L, 3, "No longer sold"), ErrorCode.RESOURCE_NOT_FOUND);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    // ---------- fixtures ----------

    /** Saved lens 5 "L001", version 3, without price list. */
    private LensProduct lens(LensProductStatus status, Integer pair, Integer piece) {
        return LensProduct.builder().id(LENS_ID).daisyCode("L001").nameDaisy("Lens 1").status(status)
                .retailPricePair(money(pair)).retailPricePiece(money(piece)).version(3).build();
    }

    private LensProduct existing(LensProductStatus status, Integer pair, Integer piece) {
        LensProduct lens = lens(status, pair, piece);
        when(lensProductRepository.findById(LENS_ID)).thenReturn(Optional.of(lens));
        return lens;
    }

    private BigDecimal money(Integer amount) {
        return amount == null ? null : BigDecimal.valueOf(amount);
    }

    /** Every reference has the id 1; no color, color feature, status and LensWare code. */
    private SaveLensProductRequest request(Integer pair, Integer piece) {
        SaveLensProductRequest request = new SaveLensProductRequest();
        request.setDaisyCode(" L001 ");
        request.setNameDaisy(" New lens ");
        request.setBrandId(1L);
        request.setLensTypeId(1L);
        request.setLensDesignId(1L);
        request.setVisionZoneId(1L);
        request.setRefractiveIndexId(1L);
        request.setLensMaterialId(1L);
        request.setCoatingId(1L);
        request.setRetailPricePair(money(pair));
        request.setRetailPricePiece(money(piece));
        request.setVersion(3);
        return request;
    }

    /** The changed reference does not exist: nothing is saved. */
    private void assertUnknownReference(Consumer<SaveLensProductRequest> change) {
        SaveLensProductRequest request = request(500_000, 260_000);
        change.accept(request);

        assertError(() -> service.create(request), ErrorCode.RESOURCE_NOT_FOUND);
        verify(lensProductRepository, never()).saveAndFlush(any());
    }

    private void searchResult(LensProduct... lenses) {
        when(lensProductRepository.findAll(any(Specification.class), eq(FIRST_PAGE)))
                .thenReturn(new PageImpl<>(List.of(lenses), FIRST_PAGE, lenses.length));
    }

    private LensProductFilter availability(String availability) {
        LensProductFilter filter = new LensProductFilter();
        filter.setAvailability(availability);
        return filter;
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
