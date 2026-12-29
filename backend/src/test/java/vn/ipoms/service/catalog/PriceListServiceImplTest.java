package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.PriceListFilter;
import vn.ipoms.dto.request.catalog.PublishPriceListRequest;
import vn.ipoms.dto.request.catalog.SavePriceListRequest;
import vn.ipoms.dto.response.catalog.PriceListResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.PriceList;
import vn.ipoms.entity.catalog.PriceListItem;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.PriceListStatus;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.PriceListRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.catalog.impl.PriceListServiceImpl;

/** Unit tests of PriceListServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class PriceListServiceImplTest {

    private static final Long USER_ID = 1L;
    private static final Long LIST_ID = 20L;
    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20);
    private static final LocalDate TOMORROW = LocalDate.now().plusDays(1);

    @Mock private PriceListRepository repository;
    @Mock private LensProductRepository lensProductRepository;
    @Mock private AdditionalServiceRepository additionalServiceRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private PriceListServiceImpl service;

    @BeforeEach
    void setUp() {
        signIn();
        lenient().when(repository.saveAndFlush(any(PriceList.class))).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
    }

    // ---------- getPriceLists ----------

    @Test
    @DisplayName("UTC001 getPriceLists: one list per kind of effective date")
    void showsTheApplicabilityOfEachList() {
        LocalDate today = LocalDate.now();
        when(repository.findAll(any(Specification.class), eq(FIRST_PAGE))).thenReturn(new PageImpl<>(List.of(
                list(21L, PriceListStatus.DRAFT, null), list(22L, PriceListStatus.PUBLISHED, TOMORROW),
                list(23L, PriceListStatus.ARCHIVED, today), list(24L, PriceListStatus.PUBLISHED, today))));

        PageResponse<PriceListResponse> page = service.getPriceLists(new PriceListFilter(), FIRST_PAGE);

        assertThat(page.content()).extracting(PriceListResponse::applicability)
                .containsExactly("FUTURE", "FUTURE", "PAST", "CURRENT");
        assertThat(page.content()).extracting(PriceListResponse::items).containsOnlyNulls();
    }

    @Test
    @DisplayName("UTC002 getPriceLists: no price list")
    void returnsAnEmptyPage() {
        when(repository.findAll(any(Specification.class), eq(FIRST_PAGE))).thenReturn(Page.empty());

        assertThat(service.getPriceLists(new PriceListFilter(), FIRST_PAGE).content()).isEmpty();
    }

    // ---------- getPriceList ----------

    @Test
    @DisplayName("UTC003 getPriceList: lens and service prices, some of them missing")
    void showsThePricesAndCountsTheMissingOnes() {
        AdditionalService extra = extra(PriceUnit.PAIR);
        PriceList list = existing(PriceListStatus.PUBLISHED, LocalDate.now(), lensPrice(lens(), 500_000, 260_000),
                lensPrice(lens(), null, 260_000), lensPrice(lens(), 500_000, null), servicePrice(extra, 50_000, null),
                servicePrice(extra, null, 30_000), servicePrice(extra, null, null));
        list.setPublishedBy(User.builder().id(USER_ID).username("admin").build());

        PriceListResponse response = service.getPriceList(LIST_ID);

        assertThat(response.itemCount()).isEqualTo(6);
        assertThat(response.missingPriceCount()).isEqualTo(3);
        assertThat(response.publishedBy()).isEqualTo(new PriceListResponse.UserRef(USER_ID, "admin"));
        assertThat(response.items().get(0)).isEqualTo(new PriceListResponse.Item(
                null, 5L, null, "L001", "Lens 1", money(500_000), money(260_000)));
        assertThat(response.items().get(3)).isEqualTo(new PriceListResponse.Item(
                null, null, 7L, "000007", "Tint", money(50_000), null));
    }

    @Test
    @DisplayName("UTC004 getPriceList: price list does not exist")
    void refusesAnUnknownList() {
        assertError(() -> service.getPriceList(99L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- create ----------

    @Test
    @DisplayName("UTC005 create: lens and service prices")
    void createsADraft() {
        LensProduct lens = lens();
        AdditionalService extra = extra(PriceUnit.PAIR);
        when(lensProductRepository.findById(5L)).thenReturn(Optional.of(lens));
        when(additionalServiceRepository.findById(7L)).thenReturn(Optional.of(extra));

        PriceListResponse response = service.create(request(" pl-21 ", input(5L, null, 500_000, 260_000),
                input(null, 7L, 50_000, null)));

        ArgumentCaptor<PriceList> saved = ArgumentCaptor.forClass(PriceList.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getVersionCode()).isEqualTo("PL-21");
        assertThat(saved.getValue().getStatus()).isEqualTo(PriceListStatus.DRAFT);
        assertThat(saved.getValue().getEffectiveFrom()).isEqualTo(TOMORROW);
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getItems()).extracting(PriceListItem::getLensProduct,
                PriceListItem::getAdditionalService, PriceListItem::getRetailPricePair).containsExactly(
                tuple(lens, null, money(500_000)), tuple(null, extra, money(50_000)));
        assertThat(response.itemCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("UTC006 create: copy of another list, items = null")
    void copiesThePricesOfAnotherList() {
        LensProduct lens = lens();
        AdditionalService extra = extra(PriceUnit.PAIR);
        PriceList source = existing(PriceListStatus.PUBLISHED, LocalDate.now(), lensPrice(lens, 500_000, 260_000),
                servicePrice(extra, 50_000, null));
        when(lensProductRepository.findById(5L)).thenReturn(Optional.of(lens));
        when(additionalServiceRepository.findById(7L)).thenReturn(Optional.of(extra));
        SavePriceListRequest request = request("PL-21");
        request.setCopyFromId(LIST_ID);

        PriceListResponse response = service.create(request);

        assertThat(response.items()).extracting(PriceListResponse.Item::code, PriceListResponse.Item::retailPricePair,
                PriceListResponse.Item::retailPricePiece).containsExactly(
                tuple("L001", money(500_000), money(260_000)), tuple("000007", money(50_000), null));
        assertThat(source.getItems()).hasSize(2);
    }

    @Test
    @DisplayName("UTC007 create: copy of another list, items = []")
    void copiesWhenTheItemListIsEmpty() {
        existing(PriceListStatus.PUBLISHED, LocalDate.now());
        SavePriceListRequest request = request("PL-21");
        request.setItems(List.of());
        request.setCopyFromId(LIST_ID);

        assertThat(service.create(request).itemCount()).isZero();
        verify(repository).findWithItemsById(LIST_ID);
    }

    @Test
    @DisplayName("UTC008 create: no item and no source")
    void createsAnEmptyDraft() {
        assertThat(service.create(request("PL-21")).itemCount()).isZero();
        verify(repository, never()).findWithItemsById(any());
    }

    @Test
    @DisplayName("UTC009 create: items and a source")
    void keepsTheEnteredItems() {
        when(lensProductRepository.findById(5L)).thenReturn(Optional.of(lens()));
        SavePriceListRequest request = request("PL-21", input(5L, null, 500_000, 260_000));
        request.setCopyFromId(LIST_ID);

        assertThat(service.create(request).itemCount()).isEqualTo(1);
        verify(repository, never()).findWithItemsById(any());
    }

    @Test
    @DisplayName("UTC010 create: the code is already used")
    void refusesADuplicateCode() {
        when(repository.existsByVersionCodeIgnoreCase("PL-21")).thenReturn(true);

        assertError(() -> service.create(request("PL-21")), ErrorCode.DUPLICATE_RESOURCE);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC011 create: the same lens twice")
    void refusesADuplicateItem() {
        when(lensProductRepository.findById(5L)).thenReturn(Optional.of(lens()));

        assertError(() -> service.create(request("PL-21", input(5L, null, 500_000, 260_000), input(5L, null, 1, 1))),
                ErrorCode.DUPLICATE_RESOURCE);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC012 create: lens does not exist")
    void refusesAnUnknownLens() {
        assertError(() -> service.create(request("PL-21", input(99L, null, 500_000, 260_000))),
                ErrorCode.RESOURCE_NOT_FOUND);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC013 create: service does not exist")
    void refusesAnUnknownService() {
        assertError(() -> service.create(request("PL-21", input(null, 99L, 50_000, null))),
                ErrorCode.RESOURCE_NOT_FOUND);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC014 create: source list does not exist")
    void refusesAnUnknownSource() {
        SavePriceListRequest request = request("PL-21");
        request.setCopyFromId(99L);

        assertError(() -> service.create(request), ErrorCode.RESOURCE_NOT_FOUND);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC015 create: not signed in")
    void needsASignedInUserToCreate() {
        SecurityContextHolder.clearContext();

        assertError(() -> service.create(request("PL-21")), ErrorCode.UNAUTHORIZED);
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------- update ----------

    @Test
    @DisplayName("UTC016 update: new code, date and prices")
    void replacesThePricesOfADraft() {
        PriceList list = existing(PriceListStatus.DRAFT, null, servicePrice(extra(PriceUnit.PAIR), 50_000, null));
        LensProduct lens = lens();
        when(lensProductRepository.findById(5L)).thenReturn(Optional.of(lens));

        PriceListResponse response = service.update(LIST_ID, request("pl-20b", input(5L, null, 500_000, 260_000)));

        assertThat(response.versionCode()).isEqualTo("PL-20B");
        assertThat(list.getEffectiveFrom()).isEqualTo(TOMORROW);
        assertThat(list.getItems()).extracting(PriceListItem::getLensProduct).containsExactly(lens);
        verify(repository).saveAndFlush(list);
    }

    @Test
    @DisplayName("UTC017 update: items = null")
    void keepsThePricesWithoutItems() {
        PriceList list = existing(PriceListStatus.DRAFT, null, servicePrice(extra(PriceUnit.PAIR), 50_000, null));

        assertThat(service.update(LIST_ID, request("PL-20")).itemCount()).isEqualTo(1);
        assertThat(list.getEffectiveFrom()).isEqualTo(TOMORROW);
    }

    @Test
    @DisplayName("UTC018 update: the list is published")
    void refusesToChangeAPublishedList() {
        existing(PriceListStatus.PUBLISHED, LocalDate.now());

        assertError(() -> service.update(LIST_ID, request("PL-20")), ErrorCode.PRICE_LIST_NOT_DRAFT);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC019 update: version = null")
    void refusesAMissingVersion() {
        existing(PriceListStatus.DRAFT, null);
        SavePriceListRequest request = request("PL-20");
        request.setVersion(null);

        assertError(() -> service.update(LIST_ID, request), ErrorCode.STALE_DATA);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC020 update: outdated version")
    void refusesAnOldVersion() {
        existing(PriceListStatus.DRAFT, null);
        SavePriceListRequest request = request("PL-20");
        request.setVersion(2);

        assertError(() -> service.update(LIST_ID, request), ErrorCode.STALE_DATA);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC021 update: another list has the code")
    void refusesTheCodeOfAnotherList() {
        existing(PriceListStatus.DRAFT, null);
        when(repository.existsByVersionCodeIgnoreCaseAndIdNot("PL-21", LIST_ID)).thenReturn(true);

        assertError(() -> service.update(LIST_ID, request("PL-21")), ErrorCode.DUPLICATE_RESOURCE);
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------- publish ----------

    @Test
    @DisplayName("UTC022 publish: effective today")
    void publishesAndAppliesThePrices() {
        LensProduct lens = lens();
        AdditionalService extra = extra(PriceUnit.PAIR);
        PriceList list = existing(PriceListStatus.DRAFT, LocalDate.now(), lensPrice(lens, 500_000, 260_000),
                servicePrice(extra, 50_000, null));
        activeCatalog(lens, extra);
        due(list);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(User.builder().id(USER_ID).username("admin").build());

        PriceListResponse response = service.publish(LIST_ID, publishRequest(3));

        assertThat(response.status()).isEqualTo(PriceListStatus.PUBLISHED);
        assertThat(response.publishedBy().username()).isEqualTo("admin");
        assertThat(response.applicability()).isEqualTo("CURRENT");
        assertThat(list.getPublishedAt()).isNotNull();
        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getRetailPricePiece()).isEqualByComparingTo("260000");
        assertThat(lens.getUpdatedBy()).isEqualTo(USER_ID);
        assertThat(extra.getRetailPrice()).isEqualByComparingTo("50000");
    }

    @Test
    @DisplayName("UTC023 publish: effective tomorrow")
    void keepsTheCurrentPricesUntilTheEffectiveDate() {
        LensProduct lens = lens();
        AdditionalService extra = extra(PriceUnit.PIECE);
        existing(PriceListStatus.DRAFT, TOMORROW, lensPrice(lens, 500_000, 260_000), servicePrice(extra, null, 30_000));
        activeCatalog(lens, extra);
        due();

        PriceListResponse response = service.publish(LIST_ID, publishRequest(3));

        assertThat(response.status()).isEqualTo(PriceListStatus.PUBLISHED);
        assertThat(response.applicability()).isEqualTo("FUTURE");
        assertThat(lens.getRetailPricePair()).isNull();
        verify(lensProductRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC024 publish: no effective date")
    void refusesAListWithoutDate() {
        PriceList list = existing(PriceListStatus.DRAFT, null);

        assertError(() -> service.publish(LIST_ID, publishRequest(3)), ErrorCode.PRICE_LIST_INCOMPLETE);
        assertThat(list.getStatus()).isEqualTo(PriceListStatus.DRAFT);
    }

    @Test
    @DisplayName("UTC025 publish: another published list has the same date")
    void refusesAnEffectiveDateAlreadyUsed() {
        PriceList list = existing(PriceListStatus.DRAFT, TOMORROW);
        when(repository.existsByEffectiveFromAndStatusAndIdNot(TOMORROW, PriceListStatus.PUBLISHED, LIST_ID))
                .thenReturn(true);

        assertError(() -> service.publish(LIST_ID, publishRequest(3)), ErrorCode.PRICE_LIST_DATE_CONFLICT);
        assertThat(list.getStatus()).isEqualTo(PriceListStatus.DRAFT);
    }

    @Test
    @DisplayName("UTC026 publish: lens without pair price")
    void needsThePairPriceOfALens() {
        assertIncomplete(lensPrice(lens(), null, 260_000), servicePrice(extra(PriceUnit.PAIR), 50_000, null));
    }

    @Test
    @DisplayName("UTC027 publish: lens without piece price")
    void needsThePiecePriceOfALens() {
        assertIncomplete(lensPrice(lens(), 500_000, null), servicePrice(extra(PriceUnit.PAIR), 50_000, null));
    }

    @Test
    @DisplayName("UTC028 publish: service without price")
    void needsThePriceOfAService() {
        assertIncomplete(lensPrice(lens(), 500_000, 260_000), servicePrice(extra(PriceUnit.PAIR), null, null));
    }

    @Test
    @DisplayName("UTC029 publish: the list is archived")
    void refusesToPublishAnArchivedList() {
        existing(PriceListStatus.ARCHIVED, LocalDate.now());

        assertError(() -> service.publish(LIST_ID, publishRequest(3)), ErrorCode.PRICE_LIST_NOT_DRAFT);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC030 publish: outdated version")
    void refusesToPublishAnOldVersion() {
        existing(PriceListStatus.DRAFT, TOMORROW);

        assertError(() -> service.publish(LIST_ID, publishRequest(2)), ErrorCode.STALE_DATA);
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------- activateDuePriceLists ----------

    @Test
    @DisplayName("UTC031 activateDuePriceLists: no list is due")
    void doesNothingWithoutADueList() {
        due();

        service.activateDuePriceLists();

        verify(repository, never()).saveAll(any());
        verifyNoInteractions(lensProductRepository, additionalServiceRepository);
    }

    @Test
    @DisplayName("UTC032 activateDuePriceLists: two lists are due")
    void appliesTheNewestListAndArchivesTheOther() {
        LensProduct lens = lens();
        PriceList older = list(21L, PriceListStatus.PUBLISHED, LocalDate.now().minusDays(1),
                lensPrice(lens, 400_000, 210_000));
        PriceList newest = list(22L, PriceListStatus.PUBLISHED, LocalDate.now(), lensPrice(lens, 500_000, 260_000));
        due(older, newest);

        service.activateDuePriceLists();

        assertThat(older.getStatus()).isEqualTo(PriceListStatus.ARCHIVED);
        assertThat(newest.getStatus()).isEqualTo(PriceListStatus.PUBLISHED);
        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getRetailPricePiece()).isEqualByComparingTo("260000");
        verify(repository).saveAll(List.of(older, newest));
    }

    @Test
    @DisplayName("UTC033 activateDuePriceLists: service sold per piece")
    void appliesThePiecePrice() {
        assertThat(appliedServicePrice(PriceUnit.PIECE, 50_000, 30_000)).isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("UTC034 activateDuePriceLists: service sold per order, with a pair price")
    void appliesThePairPricePerOrder() {
        assertThat(appliedServicePrice(PriceUnit.ORDER, 50_000, 30_000)).isEqualByComparingTo("50000");
    }

    @Test
    @DisplayName("UTC035 activateDuePriceLists: service sold per order, without pair price")
    void appliesThePiecePricePerOrder() {
        assertThat(appliedServicePrice(PriceUnit.ORDER, null, 30_000)).isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("UTC036 activateDuePriceLists: item without lens and service")
    void skipsAnItemWithoutTarget() {
        due(list(LIST_ID, PriceListStatus.PUBLISHED, LocalDate.now(), servicePrice(null, 1, 1)));

        service.activateDuePriceLists();

        verifyNoInteractions(lensProductRepository, additionalServiceRepository);
    }

    // ---------- fixtures ----------

    private PriceList existing(PriceListStatus status, LocalDate effectiveFrom, PriceListItem... items) {
        PriceList list = list(LIST_ID, status, effectiveFrom, items);
        when(repository.findWithItemsById(LIST_ID)).thenReturn(Optional.of(list));
        return list;
    }

    private PriceList list(Long id, PriceListStatus status, LocalDate effectiveFrom, PriceListItem... items) {
        PriceList list = PriceList.builder().id(id).versionCode("PL-" + id).status(status)
                .effectiveFrom(effectiveFrom).version(3).build();
        Arrays.stream(items).forEach(list::addItem);
        return list;
    }

    private PriceListItem lensPrice(LensProduct lens, Integer pair, Integer piece) {
        return PriceListItem.builder().lensProduct(lens).retailPricePair(money(pair))
                .retailPricePiece(money(piece)).build();
    }

    private PriceListItem servicePrice(AdditionalService extra, Integer pair, Integer piece) {
        return PriceListItem.builder().additionalService(extra).retailPricePair(money(pair))
                .retailPricePiece(money(piece)).build();
    }

    private BigDecimal money(Integer amount) {
        return amount == null ? null : BigDecimal.valueOf(amount);
    }

    private LensProduct lens() {
        return LensProduct.builder().id(5L).daisyCode("L001").nameDaisy("Lens 1").build();
    }

    private AdditionalService extra(PriceUnit unit) {
        return AdditionalService.builder().id(7L).serviceCode("000007").name("Tint").priceUnit(unit).build();
    }

    private SavePriceListRequest request(String versionCode, SavePriceListRequest.Item... items) {
        SavePriceListRequest request = new SavePriceListRequest();
        request.setVersionCode(versionCode);
        request.setEffectiveFrom(TOMORROW);
        request.setItems(items.length == 0 ? null : List.of(items));
        request.setVersion(3);
        return request;
    }

    private SavePriceListRequest.Item input(Long lensId, Long serviceId, Integer pair, Integer piece) {
        SavePriceListRequest.Item item = new SavePriceListRequest.Item();
        item.setLensProductId(lensId);
        item.setAdditionalServiceId(serviceId);
        item.setRetailPricePair(money(pair));
        item.setRetailPricePiece(money(piece));
        return item;
    }

    private PublishPriceListRequest publishRequest(Integer version) {
        PublishPriceListRequest request = new PublishPriceListRequest();
        request.setVersion(version);
        return request;
    }

    /** One active lens and one active service: both need a price before the list can be published. */
    private void activeCatalog(LensProduct lens, AdditionalService extra) {
        when(lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE)).thenReturn(List.of(lens));
        when(additionalServiceRepository.findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE))
                .thenReturn(List.of(extra));
    }

    private void due(PriceList... lists) {
        when(repository.findByStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromAsc(
                eq(PriceListStatus.PUBLISHED), any(LocalDate.class))).thenReturn(List.of(lists));
    }

    private void assertIncomplete(PriceListItem lensPrice, PriceListItem servicePrice) {
        PriceList list = existing(PriceListStatus.DRAFT, TOMORROW, lensPrice, servicePrice);
        activeCatalog(lensPrice.getLensProduct(), servicePrice.getAdditionalService());

        assertError(() -> service.publish(LIST_ID, publishRequest(3)), ErrorCode.PRICE_LIST_INCOMPLETE);
        assertThat(list.getStatus()).isEqualTo(PriceListStatus.DRAFT);
        verify(repository, never()).saveAndFlush(any());
    }

    private BigDecimal appliedServicePrice(PriceUnit unit, Integer pair, Integer piece) {
        AdditionalService extra = extra(unit);
        due(list(LIST_ID, PriceListStatus.PUBLISHED, LocalDate.now(), servicePrice(extra, pair, piece)));

        service.activateDuePriceLists();

        verify(additionalServiceRepository).save(extra);
        return extra.getRetailPrice();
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
