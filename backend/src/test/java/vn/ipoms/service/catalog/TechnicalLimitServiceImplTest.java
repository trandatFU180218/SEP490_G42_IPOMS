package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.catalog.SaveTechnicalLimitRequest;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.mapper.catalog.TechnicalLimitMapper;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.TechnicalLimitServiceImpl;

/** Unit tests of TechnicalLimitServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class TechnicalLimitServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final Long LIMIT_ID = 30L;

    @Mock private TechnicalLimitRepository repository;
    @Mock private LensTypeRepository lensTypeRepository;
    @Mock private RefractiveIndexRepository refractiveIndexRepository;
    @Mock private LensDesignRepository lensDesignRepository;
    @Spy private TechnicalLimitMapper mapper = Mappers.getMapper(TechnicalLimitMapper.class);

    @InjectMocks private TechnicalLimitServiceImpl service;

    @BeforeEach
    void setUp() {
        signIn();
        lenient().when(repository.saveAndFlush(any(TechnicalLimit.class))).thenAnswer(call -> call.getArgument(0));
        lenient().when(lensTypeRepository.findById(1L)).thenReturn(Optional.of(lensType()));
        lenient().when(refractiveIndexRepository.findById(2L)).thenReturn(Optional.of(index()));
        lenient().when(lensDesignRepository.findById(3L)).thenReturn(Optional.of(design()));
    }

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- getActiveLimits ----------

    @Test
    @DisplayName("UTC001 getActiveLimits: one active limit")
    void returnsTheActiveLimits() {
        when(repository.findAllActive()).thenReturn(List.of(limit()));

        List<TechnicalLimitResponse> limits = service.getActiveLimits();

        assertThat(limits).hasSize(1);
        assertThat(limits.get(0).id()).isEqualTo(LIMIT_ID);
        assertThat(limits.get(0).lensTypeCode()).isEqualTo("SV");
        assertThat(limits.get(0).refractiveIndexName()).isEqualTo("1.60");
        assertThat(limits.get(0).lensDesignId()).isNull();
        assertThat(limits.get(0).sphMin()).isEqualByComparingTo("-8");
        assertThat(limits.get(0).sphMax()).isEqualByComparingTo("6");
        assertThat(limits.get(0).active()).isTrue();
    }

    // ---------- getAll ----------

    @Test
    @DisplayName("UTC002 getAll: an active and an inactive limit")
    void returnsTheInactiveLimitsToo() {
        TechnicalLimit inactive = limit();
        inactive.setId(31L);
        inactive.setActive(false);
        when(repository.findAllByOrderByLensTypeIdAscRefractiveIndexIdAscLensDesignIdAsc())
                .thenReturn(List.of(limit(), inactive));

        assertThat(service.getAll()).extracting(TechnicalLimitResponse::id, TechnicalLimitResponse::active)
                .containsExactly(tuple(30L, true), tuple(31L, false));
    }

    // ---------- create ----------

    @Test
    @DisplayName("UTC003 create: limit for one design")
    void createsALimitForADesign() {
        TechnicalLimitResponse response = service.create(validRequest());

        ArgumentCaptor<TechnicalLimit> saved = ArgumentCaptor.forClass(TechnicalLimit.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(response.lensTypeName()).isEqualTo("Single vision");
        assertThat(response.lensDesignName()).isEqualTo("Aspheric");
        assertThat(response.sphMin()).isEqualByComparingTo("-10");
        assertThat(response.sphMax()).isEqualByComparingTo("8");
        assertThat(response.cylMin()).isEqualByComparingTo("-6");
        assertThat(response.cylMax()).isEqualByComparingTo("0");
        assertThat(response.mcomp()).isEqualByComparingTo("12.5");
    }

    @Test
    @DisplayName("UTC004 create: limit for every design")
    void createsALimitForEveryDesign() {
        SaveTechnicalLimitRequest request = validRequest();
        request.setLensDesignId(null);

        assertThat(service.create(request).lensDesignId()).isNull();
        verifyNoInteractions(lensDesignRepository);
    }

    @Test
    @DisplayName("UTC005 create: minimum = maximum")
    void acceptsARangeOfOneValue() {
        TechnicalLimitResponse response = service.create(request("0", "0", "0", "0", "0.01"));

        assertThat(response.sphMin()).isEqualByComparingTo(response.sphMax());
        verify(repository).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC006 create: SPH minimum above the maximum")
    void refusesAnInvertedSphRange() {
        assertRefused(request("8.25", "8", "-6", "0", "12.5"), ErrorCode.INVALID_TECHNICAL_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC007 create: CYL minimum above the maximum")
    void refusesAnInvertedCylRange() {
        assertRefused(request("-10", "8", "0.25", "0", "12.5"), ErrorCode.INVALID_TECHNICAL_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC008 create: Mcomp = 0")
    void refusesAZeroMcomp() {
        assertRefused(request("-10", "8", "-6", "0", "0"), ErrorCode.INVALID_TECHNICAL_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC009 create: an active limit already exists")
    void refusesADuplicateLimit() {
        when(repository.existsByLensTypeIdAndRefractiveIndexIdAndLensDesignIdAndActiveTrue(1L, 2L, 3L))
                .thenReturn(true);

        assertRefused(validRequest(), ErrorCode.TECHNICAL_LIMIT_CONFLICT);
    }

    @Test
    @DisplayName("UTC010 create: lens type does not exist")
    void refusesAnUnknownLensType() {
        SaveTechnicalLimitRequest request = validRequest();
        request.setLensTypeId(99L);

        assertRefused(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC011 create: index does not exist")
    void refusesAnUnknownIndex() {
        SaveTechnicalLimitRequest request = validRequest();
        request.setRefractiveIndexId(99L);

        assertRefused(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC012 create: design does not exist")
    void refusesAnUnknownDesign() {
        SaveTechnicalLimitRequest request = validRequest();
        request.setLensDesignId(99L);

        assertRefused(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC013 create: not signed in")
    void needsASignedInUserToCreate() {
        SecurityContextHolder.clearContext();

        assertRefused(validRequest(), ErrorCode.UNAUTHORIZED);
    }

    // ---------- update ----------

    @Test
    @DisplayName("UTC014 update: new ranges and design")
    void updatesTheLimit() {
        TechnicalLimit limit = existing();

        TechnicalLimitResponse response = service.update(LIMIT_ID, validRequest());

        assertThat(response.lensDesignName()).isEqualTo("Aspheric");
        assertThat(limit.getSphMin()).isEqualByComparingTo("-10");
        assertThat(limit.getSphMax()).isEqualByComparingTo("8");
        assertThat(limit.getCylMin()).isEqualByComparingTo("-6");
        assertThat(limit.getMcomp()).isEqualByComparingTo("12.5");
        assertThat(limit.isActive()).isTrue();
        assertThat(limit.getUpdatedBy()).isEqualTo(USER_ID);
        verify(repository).saveAndFlush(limit);
    }

    @Test
    @DisplayName("UTC015 update: limit does not exist")
    void refusesToUpdateAnUnknownLimit() {
        assertError(() -> service.update(99L, validRequest()), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC016 update: version = null")
    void refusesAMissingVersion() {
        existing();
        SaveTechnicalLimitRequest request = validRequest();
        request.setVersion(null);

        assertError(() -> service.update(LIMIT_ID, request), ErrorCode.STALE_DATA);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC017 update: outdated version")
    void refusesAnOldVersion() {
        existing();
        SaveTechnicalLimitRequest request = validRequest();
        request.setVersion(2);

        assertError(() -> service.update(LIMIT_ID, request), ErrorCode.STALE_DATA);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC018 update: SPH minimum above the maximum")
    void refusesAnInvertedRangeOnUpdate() {
        TechnicalLimit limit = existing();

        assertError(() -> service.update(LIMIT_ID, request("8.25", "8", "-6", "0", "12.5")),
                ErrorCode.INVALID_TECHNICAL_LIMIT_RANGE);
        assertThat(limit.getSphMin()).isEqualByComparingTo("-8");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC019 update: another active limit has the same configuration")
    void refusesAConflictOnUpdate() {
        existing();
        when(repository.existsByLensTypeIdAndRefractiveIndexIdAndLensDesignIdAndActiveTrueAndIdNot(
                1L, 2L, 3L, LIMIT_ID))
                .thenReturn(true);

        assertError(() -> service.update(LIMIT_ID, validRequest()), ErrorCode.TECHNICAL_LIMIT_CONFLICT);
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------- deactivate ----------

    @Test
    @DisplayName("UTC020 deactivate: active limit")
    void deactivatesTheLimit() {
        TechnicalLimit limit = existing();

        service.deactivate(LIMIT_ID, 3, "Old machine");

        assertThat(limit.isActive()).isFalse();
        assertThat(limit.getUpdatedBy()).isEqualTo(USER_ID);
        verify(repository).saveAndFlush(limit);
    }

    @Test
    @DisplayName("UTC021 deactivate: outdated version")
    void refusesToDeactivateAnOldVersion() {
        TechnicalLimit limit = existing();

        assertError(() -> service.deactivate(LIMIT_ID, 2, "Old machine"), ErrorCode.STALE_DATA);
        assertThat(limit.isActive()).isTrue();
    }

    @Test
    @DisplayName("UTC022 deactivate: limit does not exist")
    void refusesToDeactivateAnUnknownLimit() {
        assertError(() -> service.deactivate(99L, 3, "Old machine"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- fixtures ----------

    private LensType lensType() {
        return LensType.builder().id(1L).code("SV").name("Single vision").build();
    }

    private RefractiveIndex index() {
        return RefractiveIndex.builder().id(2L).name("1.60").build();
    }

    private LensDesign design() {
        return LensDesign.builder().id(3L).name("Aspheric").build();
    }

    /** Saved limit 30: SPH -8..6, CYL -4..0, Mcomp 10, version 3. */
    private TechnicalLimit limit() {
        return TechnicalLimit.builder().id(LIMIT_ID).lensType(lensType()).refractiveIndex(index())
                .sphMin(new BigDecimal("-8")).sphMax(new BigDecimal("6")).cylMin(new BigDecimal("-4"))
                .mcomp(BigDecimal.TEN).version(3).build();
    }

    private TechnicalLimit existing() {
        TechnicalLimit limit = limit();
        when(repository.findById(LIMIT_ID)).thenReturn(Optional.of(limit));
        return limit;
    }

    private SaveTechnicalLimitRequest request(String sphMin, String sphMax, String cylMin, String cylMax,
                                              String mcomp) {
        SaveTechnicalLimitRequest request = new SaveTechnicalLimitRequest();
        request.setLensTypeId(1L);
        request.setRefractiveIndexId(2L);
        request.setLensDesignId(3L);
        request.setSphMin(new BigDecimal(sphMin));
        request.setSphMax(new BigDecimal(sphMax));
        request.setCylMin(new BigDecimal(cylMin));
        request.setCylMax(new BigDecimal(cylMax));
        request.setMcomp(new BigDecimal(mcomp));
        request.setVersion(3);
        return request;
    }

    private SaveTechnicalLimitRequest validRequest() {
        return request("-10", "8", "-6", "0", "12.5");
    }

    private void assertRefused(SaveTechnicalLimitRequest request, ErrorCode expected) {
        assertError(() -> service.create(request), expected);
        verify(repository, never()).saveAndFlush(any());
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
