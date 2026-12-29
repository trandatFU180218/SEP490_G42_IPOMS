package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest.ServiceRuleInput;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse.ServiceRuleDto;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.ColorFeature;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.ServiceGroup;
import vn.ipoms.entity.catalog.ServiceRule;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.TintType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.mapper.catalog.AdditionalServiceMapper;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.ServiceGroupRepository;
import vn.ipoms.repository.catalog.ServiceRuleRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.AdditionalServiceServiceImpl;

/** Unit tests of AdditionalServiceServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class AdditionalServiceServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final Long SERVICE_ID = 7L;

    @Mock private AdditionalServiceRepository additionalServiceRepository;
    @Mock private LensProductRepository lensProductRepository;
    @Mock private ServiceGroupRepository serviceGroupRepository;
    @Mock private ServiceRuleRepository serviceRuleRepository;
    @Mock private LensTypeRepository lensTypeRepository;
    @Spy private AdditionalServiceMapper mapper = Mappers.getMapper(AdditionalServiceMapper.class);

    @InjectMocks private AdditionalServiceServiceImpl service;

    @BeforeEach
    void setUp() {
        signIn("CATALOG_MANAGE");
        lenient().when(additionalServiceRepository.saveAndFlush(any(AdditionalService.class)))
                .thenAnswer(call -> call.getArgument(0));
        lenient().when(serviceRuleRepository.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));
        lenient().when(serviceGroupRepository.findById(2L)).thenReturn(Optional.of(group()));
        lenient().when(lensTypeRepository.findById(1L)).thenReturn(Optional.of(lensType(1L)));
    }

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- getAdditionalServices ----------

    @Test
    @DisplayName("UTC001 getAdditionalServices: services on sale")
    void returnsTheActiveServices() {
        when(additionalServiceRepository.findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE))
                .thenReturn(List.of(extra(ActiveStatus.ACTIVE)));

        List<AdditionalServiceResponse> services = service.getAdditionalServices(null, false);

        assertThat(services).hasSize(1);
        assertThat(services.get(0).getServiceGroupName()).isEqualTo("Tint");
        assertThat(services.get(0).getRules()).isEmpty();
        verifyNoInteractions(serviceRuleRepository);
    }

    @Test
    @DisplayName("UTC002 getAdditionalServices: photochromic lens")
    void filtersForAPhotochromicLens() {
        photochromicFilter(ColorFeature.builder().photochromic(true).build(), true);
    }

    @Test
    @DisplayName("UTC003 getAdditionalServices: lens with another color feature")
    void filtersForALensThatIsNotPhotochromic() {
        photochromicFilter(ColorFeature.builder().photochromic(false).build(), false);
    }

    @Test
    @DisplayName("UTC004 getAdditionalServices: lens without color feature")
    void filtersForAClearLens() {
        photochromicFilter(null, false);
    }

    @Test
    @DisplayName("UTC005 getAdditionalServices: lens is not on sale")
    void refusesAnUnavailableLens() {
        assertError(() -> service.getAdditionalServices(99L, false), ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(additionalServiceRepository);
    }

    @Test
    @DisplayName("UTC006 getAdditionalServices: administration list")
    void returnsEveryServiceWithItsRules() {
        AdditionalService inactive = extra(ActiveStatus.INACTIVE);
        AdditionalService other = extra(ActiveStatus.ACTIVE);
        other.setId(8L);
        when(additionalServiceRepository.findAllByOrderByServiceGroupNameAscNameAsc())
                .thenReturn(List.of(inactive, other));
        when(serviceRuleRepository.findByAdditionalServiceIdInOrderByIdAsc(List.of(7L, 8L))).thenReturn(List.of(
                rule(inactive, lensType(1L), true, false), rule(inactive, null, false, false)));

        List<AdditionalServiceResponse> services = service.getAdditionalServices(null, true);

        assertThat(services.get(0).getStatus()).isEqualTo(ActiveStatus.INACTIVE);
        assertThat(services.get(0).getRules()).containsExactly(new ServiceRuleDto(1L, null, true, false),
                new ServiceRuleDto(null, null, false, false));
        assertThat(services.get(1).getRules()).isEmpty();
    }

    @Test
    @DisplayName("UTC007 getAdditionalServices: administration list without service")
    void returnsAnEmptyAdministrationList() {
        when(additionalServiceRepository.findAllByOrderByServiceGroupNameAscNameAsc()).thenReturn(List.of());

        assertThat(service.getAdditionalServices(null, true)).isEmpty();
        verifyNoInteractions(serviceRuleRepository);
    }

    @Test
    @DisplayName("UTC008 getAdditionalServices: administration list without permission")
    void needsThePermissionToSeeInactiveServices() {
        signIn("ROLE_SALES");

        assertError(() -> service.getAdditionalServices(null, true), ErrorCode.FORBIDDEN);
        verifyNoInteractions(additionalServiceRepository);
    }

    @Test
    @DisplayName("UTC009 getAdditionalServices: administration list for one lens")
    void refusesALensInTheAdministrationList() {
        assertError(() -> service.getAdditionalServices(5L, true), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(additionalServiceRepository);
    }

    // ---------- create ----------

    @Test
    @DisplayName("UTC010 create: service without rules")
    void createsAServiceWithoutRules() {
        AdditionalServiceResponse response = service.create(request());

        ArgumentCaptor<AdditionalService> saved = ArgumentCaptor.forClass(AdditionalService.class);
        verify(additionalServiceRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(response.getName()).isEqualTo("Gradient tint");
        assertThat(response.getServiceGroupName()).isEqualTo("Tint");
        assertThat(response.getRetailPrice()).isEqualByComparingTo("60000");
        assertThat(response.getPriceUnit()).isEqualTo(PriceUnit.PIECE);
        assertThat(response.getNote()).isEqualTo("New price");
        assertThat(response.getRules()).isEmpty();
        verifyNoInteractions(serviceRuleRepository);
    }

    @Test
    @DisplayName("UTC011 create: service with two rules")
    void createsAServiceWithItsRules() {
        AdditionalServiceResponse response = service.create(request(
                new ServiceRuleInput(1L, new BigDecimal("1.60"), null, true),
                new ServiceRuleInput(null, null, false, null)));

        assertThat(response.getRules()).containsExactly(new ServiceRuleDto(1L, new BigDecimal("1.60"), true, true),
                new ServiceRuleDto(null, null, false, false));
    }

    @Test
    @DisplayName("UTC012 create: note = blank")
    void savesABlankNoteAsNull() {
        SaveAdditionalServiceRequest request = request();
        request.setNote("   ");

        assertThat(service.create(request).getNote()).isNull();
    }

    @Test
    @DisplayName("UTC013 create: note = null")
    void acceptsAServiceWithoutNote() {
        SaveAdditionalServiceRequest request = request();
        request.setNote(null);

        assertThat(service.create(request).getNote()).isNull();
    }

    @Test
    @DisplayName("UTC014 create: mandatory service, none exists")
    void createsTheMandatoryService() {
        SaveAdditionalServiceRequest request = request();
        request.setMandatoryOverLimit(true);

        assertThat(service.create(request).isMandatoryOverLimit()).isTrue();
    }

    @Test
    @DisplayName("UTC015 create: mandatory service, one exists")
    void allowsOnlyOneMandatoryService() {
        when(additionalServiceRepository.findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE))
                .thenReturn(Optional.of(extra(ActiveStatus.ACTIVE)));
        SaveAdditionalServiceRequest request = request();
        request.setMandatoryOverLimit(true);

        assertNotCreated(request, ErrorCode.MANDATORY_SERVICE_EXISTS);
    }

    @Test
    @DisplayName("UTC016 create: the code is already used")
    void refusesADuplicateCode() {
        when(additionalServiceRepository.existsByServiceCode("000007")).thenReturn(true);

        assertNotCreated(request(), ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    @DisplayName("UTC017 create: the name is already used")
    void refusesADuplicateName() {
        when(additionalServiceRepository.existsByNameIgnoreCase("Gradient tint")).thenReturn(true);

        assertNotCreated(request(), ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    @DisplayName("UTC018 create: group does not exist")
    void refusesAnUnknownGroup() {
        SaveAdditionalServiceRequest request = request();
        request.setServiceGroupId(99L);

        assertNotCreated(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC019 create: not signed in")
    void needsASignedInUserToCreate() {
        SecurityContextHolder.clearContext();

        assertNotCreated(request(), ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("UTC020 create: two rules for the same lens type")
    void refusesTwoRulesForOneLensType() {
        ServiceRuleInput rule = new ServiceRuleInput(1L, null, true, false);

        assertError(() -> service.create(request(rule, rule)), ErrorCode.BAD_REQUEST);
        verify(serviceRuleRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("UTC021 create: rule requires photochromic but does not allow it")
    void refusesAContradictoryRule() {
        assertError(() -> service.create(request(new ServiceRuleInput(1L, null, false, true))), ErrorCode.BAD_REQUEST);
        verify(serviceRuleRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("UTC022 create: lens type of a rule does not exist")
    void refusesARuleForAnUnknownLensType() {
        assertError(() -> service.create(request(new ServiceRuleInput(99L, null, true, false))),
                ErrorCode.RESOURCE_NOT_FOUND);
        verify(serviceRuleRepository, never()).saveAll(anyList());
    }

    // ---------- update ----------

    @Test
    @DisplayName("UTC023 update: new name, price and note")
    void updatesTheService() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);
        existingRules(rule(extra, null, true, false));

        AdditionalServiceResponse response = service.update(SERVICE_ID, request());

        assertThat(extra.getName()).isEqualTo("Gradient tint");
        assertThat(extra.getRetailPrice()).isEqualByComparingTo("60000");
        assertThat(extra.getPriceUnit()).isEqualTo(PriceUnit.PIECE);
        assertThat(extra.getNote()).isEqualTo("New price");
        assertThat(extra.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(response.getTintType()).isEqualTo(TintType.SOLID);
        assertThat(response.getRules()).containsExactly(new ServiceRuleDto(null, null, true, false));
        verify(serviceRuleRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("UTC024 update: tintType = null is sent")
    void clearsTheTintType() {
        existing(ActiveStatus.ACTIVE);
        SaveAdditionalServiceRequest request = request();
        request.setTintType(null);

        assertThat(service.update(SERVICE_ID, request).getTintType()).isNull();
    }

    @Test
    @DisplayName("UTC025 update: tintType = GRADIENT is sent")
    void changesTheTintType() {
        existing(ActiveStatus.ACTIVE);
        SaveAdditionalServiceRequest request = request();
        request.setTintType(TintType.GRADIENT);

        assertThat(service.update(SERVICE_ID, request).getTintType()).isEqualTo(TintType.GRADIENT);
    }

    @Test
    @DisplayName("UTC026 update: rules changed, added and removed")
    void replacesTheRules() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);
        ServiceRule kept = rule(extra, lensType(1L), true, true);
        ServiceRule removed = rule(extra, lensType(2L), true, false);
        existingRules(kept, removed);
        ArgumentCaptor<Iterable<ServiceRule>> deleted = ArgumentCaptor.captor();

        AdditionalServiceResponse response = service.update(SERVICE_ID, request(
                new ServiceRuleInput(1L, new BigDecimal("1.67"), null, null),
                new ServiceRuleInput(null, null, false, false)));

        assertThat(kept.getMinIndexValue()).isEqualByComparingTo("1.67");
        assertThat(response.getRules()).containsExactly(new ServiceRuleDto(1L, new BigDecimal("1.67"), true, true),
                new ServiceRuleDto(null, null, false, false));
        assertThat(extra.getUpdatedAt()).isNotNull();
        verify(serviceRuleRepository).deleteAll(deleted.capture());
        assertThat(deleted.getValue()).containsExactly(removed);
    }

    @Test
    @DisplayName("UTC027 update: the saved rules have a duplicate lens type")
    void refusesDuplicateSavedRules() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);
        existingRules(rule(extra, null, true, false), rule(extra, null, true, false));

        assertError(() -> service.update(SERVICE_ID, request(new ServiceRuleInput(1L, null, true, false))),
                ErrorCode.BAD_REQUEST);
        verify(serviceRuleRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("UTC028 update: service does not exist")
    void refusesToUpdateAnUnknownService() {
        assertNotUpdated(request(), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC029 update: version = null")
    void refusesAMissingVersion() {
        existing(ActiveStatus.ACTIVE);
        SaveAdditionalServiceRequest request = request();
        request.setVersion(null);

        assertNotUpdated(request, ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC030 update: outdated version")
    void refusesAnOldVersion() {
        existing(ActiveStatus.ACTIVE);
        SaveAdditionalServiceRequest request = request();
        request.setVersion(2);

        assertNotUpdated(request, ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC031 update: another service has the name")
    void refusesTheNameOfAnotherService() {
        existing(ActiveStatus.ACTIVE);
        when(additionalServiceRepository.existsByNameIgnoreCaseAndIdNot("Gradient tint", SERVICE_ID)).thenReturn(true);

        assertNotUpdated(request(), ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    @DisplayName("UTC032 update: group does not exist")
    void refusesAnUnknownGroupOnUpdate() {
        existing(ActiveStatus.ACTIVE);
        SaveAdditionalServiceRequest request = request();
        request.setServiceGroupId(99L);

        assertNotUpdated(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC033 update: the mandatory service itself")
    void updatesTheMandatoryService() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);
        when(additionalServiceRepository.findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE))
                .thenReturn(Optional.of(extra));
        SaveAdditionalServiceRequest request = request();
        request.setMandatoryOverLimit(true);

        assertThat(service.update(SERVICE_ID, request).isMandatoryOverLimit()).isTrue();
    }

    @Test
    @DisplayName("UTC034 update: another service is mandatory")
    void refusesASecondMandatoryService() {
        existing(ActiveStatus.ACTIVE);
        AdditionalService other = extra(ActiveStatus.ACTIVE);
        other.setId(8L);
        when(additionalServiceRepository.findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE))
                .thenReturn(Optional.of(other));
        SaveAdditionalServiceRequest request = request();
        request.setMandatoryOverLimit(true);

        assertNotUpdated(request, ErrorCode.MANDATORY_SERVICE_EXISTS);
    }

    // ---------- deactivate ----------

    @Test
    @DisplayName("UTC035 deactivate: normal service")
    void deactivatesTheService() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);

        service.deactivate(SERVICE_ID, 3, "No longer sold");

        assertThat(extra.getStatus()).isEqualTo(ActiveStatus.INACTIVE);
        assertThat(extra.getUpdatedBy()).isEqualTo(USER_ID);
        verify(additionalServiceRepository).saveAndFlush(extra);
    }

    @Test
    @DisplayName("UTC036 deactivate: active mandatory service")
    void protectsTheMandatoryService() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);
        extra.setMandatoryOverLimit(true);

        assertError(() -> service.deactivate(SERVICE_ID, 3, "No longer sold"), ErrorCode.MANDATORY_SERVICE_PROTECTED);
        assertThat(extra.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC037 deactivate: mandatory service already inactive")
    void acceptsAnInactiveMandatoryService() {
        AdditionalService extra = existing(ActiveStatus.INACTIVE);
        extra.setMandatoryOverLimit(true);

        service.deactivate(SERVICE_ID, 3, "No longer sold");

        assertThat(extra.getStatus()).isEqualTo(ActiveStatus.INACTIVE);
    }

    @Test
    @DisplayName("UTC038 deactivate: outdated version")
    void refusesToDeactivateAnOldVersion() {
        AdditionalService extra = existing(ActiveStatus.ACTIVE);

        assertError(() -> service.deactivate(SERVICE_ID, 2, "No longer sold"), ErrorCode.STALE_DATA);
        assertThat(extra.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC039 deactivate: service does not exist")
    void refusesToDeactivateAnUnknownService() {
        assertError(() -> service.deactivate(99L, 3, "No longer sold"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- fixtures ----------

    private ServiceGroup group() {
        return ServiceGroup.builder().id(2L).name("Tint").build();
    }

    private LensType lensType(Long id) {
        return LensType.builder().id(id).build();
    }

    /** Saved service 7: code 000007, 50,000 VND per pair, SOLID tint, version 3. */
    private AdditionalService extra(ActiveStatus status) {
        return AdditionalService.builder().id(SERVICE_ID).serviceCode("000007").name("Solid tint")
                .serviceGroup(group()).retailPrice(BigDecimal.valueOf(50_000)).priceUnit(PriceUnit.PAIR)
                .tintType(TintType.SOLID).status(status).version(3).build();
    }

    private AdditionalService existing(ActiveStatus status) {
        AdditionalService extra = extra(status);
        when(additionalServiceRepository.findById(SERVICE_ID)).thenReturn(Optional.of(extra));
        return extra;
    }

    private ServiceRule rule(AdditionalService extra, LensType lensType, boolean allowed, boolean required) {
        return ServiceRule.builder().additionalService(extra).lensType(lensType)
                .photochromicAllowed(allowed).photochromicRequired(required).build();
    }

    private void existingRules(ServiceRule... rules) {
        when(serviceRuleRepository.findByAdditionalServiceIdInOrderByIdAsc(List.of(SERVICE_ID)))
                .thenReturn(List.of(rules));
    }

    private SaveAdditionalServiceRequest request(ServiceRuleInput... rules) {
        SaveAdditionalServiceRequest request = new SaveAdditionalServiceRequest();
        request.setServiceCode("000007");
        request.setName(" Gradient tint ");
        request.setServiceGroupId(2L);
        request.setRetailPrice(BigDecimal.valueOf(60_000));
        request.setPriceUnit(PriceUnit.PIECE);
        request.setNote(" New price ");
        request.setRules(rules.length == 0 ? null : List.of(rules));
        request.setVersion(3);
        return request;
    }

    private void photochromicFilter(ColorFeature feature, boolean expected) {
        LensProduct lens = LensProduct.builder().id(5L).lensType(lensType(1L)).colorFeature(feature)
                .refractiveIndex(RefractiveIndex.builder().indexValue(new BigDecimal("1.60")).build()).build();
        when(lensProductRepository.findByIdAndStatus(5L, LensProductStatus.ACTIVE)).thenReturn(Optional.of(lens));
        when(additionalServiceRepository.findSelectableForLens(ActiveStatus.ACTIVE, 1L, new BigDecimal("1.60"),
                expected)).thenReturn(List.of(extra(ActiveStatus.ACTIVE)));

        assertThat(service.getAdditionalServices(5L, false)).extracting(AdditionalServiceResponse::getId)
                .containsExactly(SERVICE_ID);
    }

    private void assertNotCreated(SaveAdditionalServiceRequest request, ErrorCode expected) {
        assertError(() -> service.create(request), expected);
        verify(additionalServiceRepository, never()).saveAndFlush(any());
    }

    private void assertNotUpdated(SaveAdditionalServiceRequest request, ErrorCode expected) {
        assertError(() -> service.update(SERVICE_ID, request), expected);
        verify(additionalServiceRepository, never()).saveAndFlush(any());
    }

    private void signIn(String... authorities) {
        List<SimpleGrantedAuthority> granted = Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList();
        UserPrincipal user = UserPrincipal.builder().id(USER_ID).authorities(granted).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, granted));
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }
}
