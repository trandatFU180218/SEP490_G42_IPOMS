package vn.ipoms.service.catalog.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.PriceListFilter;
import vn.ipoms.dto.request.catalog.PublishPriceListRequest;
import vn.ipoms.dto.request.catalog.SavePriceListRequest;
import vn.ipoms.dto.response.catalog.PriceListResponse;
import vn.ipoms.entity.catalog.PriceList;
import vn.ipoms.entity.catalog.PriceListItem;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.PriceListStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.PriceListRepository;
import vn.ipoms.repository.catalog.PriceListSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.PriceListService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PriceListServiceImpl implements PriceListService {
    private final PriceListRepository repository;
    private final LensProductRepository lensProductRepository;
    private final AdditionalServiceRepository additionalServiceRepository;
    private final UserRepository userRepository;

    @Override
    public PageResponse<PriceListResponse> getPriceLists(PriceListFilter filter, Pageable pageable) {
        return PageResponse.from(repository.findAll(PriceListSpecification.from(filter), pageable),
                priceList -> toResponse(priceList, false));
    }

    @Override
    public PriceListResponse getPriceList(Long id) {
        return toResponse(find(id), true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "PriceList", reasonArgument = 0, reasonRequired = false)
    public PriceListResponse create(SavePriceListRequest request) {
        normalize(request);
        if (repository.existsByVersionCodeIgnoreCase(request.getVersionCode())) {
            throw new DuplicateResourceException("versionCode", request.getVersionCode());
        }
        PriceList list = PriceList.builder().versionCode(request.getVersionCode())
                .effectiveFrom(request.getEffectiveFrom()).createdBy(currentUserId()).build();
        List<SavePriceListRequest.Item> items = request.getItems();
        if ((items == null || items.isEmpty()) && request.getCopyFromId() != null) {
            items = copyItems(find(request.getCopyFromId()));
        }
        replaceItems(list, items);
        return toResponse(repository.saveAndFlush(list), true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "PriceList", reasonArgument = 1, reasonRequired = false)
    public PriceListResponse update(Long id, SavePriceListRequest request) {
        PriceList list = find(id);
        requireDraftAndVersion(list, request.getVersion());
        normalize(request);
        if (repository.existsByVersionCodeIgnoreCaseAndIdNot(request.getVersionCode(), id)) {
            throw new DuplicateResourceException("versionCode", request.getVersionCode());
        }
        list.setVersionCode(request.getVersionCode());
        list.setEffectiveFrom(request.getEffectiveFrom());
        if (request.getItems() != null) replaceItems(list, request.getItems());
        return toResponse(repository.saveAndFlush(list), true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.PUBLISH, entity = "PriceList", reasonArgument = 1, reasonRequired = false)
    public PriceListResponse publish(Long id, PublishPriceListRequest request) {
        PriceList list = find(id);
        requireDraftAndVersion(list, request.getVersion());
        if (list.getEffectiveFrom() == null) throw new AppException(ErrorCode.PRICE_LIST_INCOMPLETE);
        if (repository.existsByEffectiveFromAndStatusAndIdNot(list.getEffectiveFrom(), PriceListStatus.PUBLISHED, id)) {
            throw new AppException(ErrorCode.PRICE_LIST_DATE_CONFLICT);
        }
        validateComplete(list);
        list.setStatus(PriceListStatus.PUBLISHED);
        list.setPublishedAt(LocalDateTime.now());
        list.setPublishedBy(userRepository.getReferenceById(currentUserId()));
        repository.saveAndFlush(list);
        activateDuePriceLists();
        return toResponse(list, true);
    }

    @Override
    @Transactional
    public void activateDuePriceLists() {
        List<PriceList> due = repository.findByStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromAsc(
                PriceListStatus.PUBLISHED, LocalDate.now());
        if (due.isEmpty()) return;
        PriceList active = due.get(due.size() - 1);
        for (PriceList list : due) {
            if (!list.getId().equals(active.getId())) list.setStatus(PriceListStatus.ARCHIVED);
        }
        applyPrices(active);
        repository.saveAll(due);
    }

    /**
     * Also run by the nightly job, where nobody is signed in: the prices are recorded as changed by the person who
     * published the list, or by nobody when the list has no publisher.
     */
    private void applyPrices(PriceList list) {
        Long publisherId = list.getPublishedBy() == null ? null : list.getPublishedBy().getId();
        for (PriceListItem item : list.getItems()) {
            if (item.getLensProduct() != null) {
                item.getLensProduct().setRetailPricePair(item.getRetailPricePair());
                item.getLensProduct().setRetailPricePiece(item.getRetailPricePiece());
                item.getLensProduct().setUpdatedBy(publisherId);
                lensProductRepository.save(item.getLensProduct());
            } else if (item.getAdditionalService() != null) {
                var service = item.getAdditionalService();
                BigDecimal price = switch (service.getPriceUnit()) {
                    case PAIR -> item.getRetailPricePair();
                    case PIECE -> item.getRetailPricePiece();
                    case ORDER -> item.getRetailPricePair() != null
                            ? item.getRetailPricePair()
                            : item.getRetailPricePiece();
                };
                service.setRetailPrice(price);
                service.setUpdatedBy(publisherId);
                additionalServiceRepository.save(service);
            }
        }
    }

    private void validateComplete(PriceList list) {
        long activeLens = lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE).size();
        long activeServices = additionalServiceRepository
                .findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE).size();
        long lensItems = list.getItems().stream().filter(i -> i.getLensProduct() != null
                && i.getRetailPricePair() != null && i.getRetailPricePiece() != null).count();
        long serviceItems = list.getItems().stream().filter(i -> i.getAdditionalService() != null
                && (i.getRetailPricePair() != null || i.getRetailPricePiece() != null)).count();
        if (lensItems < activeLens || serviceItems < activeServices) throw new AppException(ErrorCode.PRICE_LIST_INCOMPLETE);
    }

    private void replaceItems(PriceList list, List<SavePriceListRequest.Item> inputs) {
        list.getItems().clear();
        if (inputs == null) return;
        Set<String> targets = new HashSet<>();
        for (SavePriceListRequest.Item input : inputs) {
            String target = input.getLensProductId() != null ? "L" + input.getLensProductId() : "S" + input.getAdditionalServiceId();
            if (!targets.add(target)) throw new DuplicateResourceException("item", target);
            PriceListItem item = PriceListItem.builder().retailPricePair(input.getRetailPricePair())
                    .retailPricePiece(input.getRetailPricePiece()).build();
            if (input.getLensProductId() != null) item.setLensProduct(lensProductRepository.findById(input.getLensProductId())
                    .orElseThrow(ResourceNotFoundException::new));
            else item.setAdditionalService(additionalServiceRepository.findById(input.getAdditionalServiceId())
                    .orElseThrow(ResourceNotFoundException::new));
            list.addItem(item);
        }
    }

    private List<SavePriceListRequest.Item> copyItems(PriceList source) {
        List<SavePriceListRequest.Item> result = new ArrayList<>();
        for (PriceListItem item : source.getItems()) {
            SavePriceListRequest.Item copy = new SavePriceListRequest.Item();
            copy.setLensProductId(item.getLensProduct() == null ? null : item.getLensProduct().getId());
            copy.setAdditionalServiceId(item.getAdditionalService() == null ? null : item.getAdditionalService().getId());
            copy.setRetailPricePair(item.getRetailPricePair()); copy.setRetailPricePiece(item.getRetailPricePiece());
            result.add(copy);
        }
        return result;
    }

    private PriceListResponse toResponse(PriceList list, boolean includeItems) {
        List<PriceListResponse.Item> items = includeItems ? list.getItems().stream().map(item -> {
            var lens = item.getLensProduct(); var service = item.getAdditionalService();
            return new PriceListResponse.Item(item.getId(), lens == null ? null : lens.getId(),
                    service == null ? null : service.getId(), lens == null ? service.getServiceCode() : lens.getDaisyCode(),
                    lens == null ? service.getName() : lens.getNameDaisy(), item.getRetailPricePair(), item.getRetailPricePiece());
        }).toList() : null;
        int missing = (int) list.getItems().stream().filter(i -> i.getLensProduct() != null
                ? i.getRetailPricePair() == null || i.getRetailPricePiece() == null
                : i.getRetailPricePair() == null && i.getRetailPricePiece() == null).count();
        String applicability = list.getEffectiveFrom() == null ? "FUTURE"
                : list.getEffectiveFrom().isAfter(LocalDate.now()) ? "FUTURE"
                : list.getStatus() == PriceListStatus.ARCHIVED ? "PAST" : "CURRENT";
        return PriceListResponse.builder().id(list.getId()).versionCode(list.getVersionCode())
                .effectiveFrom(list.getEffectiveFrom()).status(list.getStatus()).applicability(applicability)
                .itemCount(list.getItems().size()).missingPriceCount(missing).createdBy(list.getCreatedBy())
                .createdAt(list.getCreatedAt()).publishedBy(list.getPublishedBy() == null ? null
                        : new PriceListResponse.UserRef(list.getPublishedBy().getId(), list.getPublishedBy().getUsername()))
                .publishedAt(list.getPublishedAt()).items(items).version(list.getVersion()).build();
    }

    private void normalize(SavePriceListRequest request) {
        request.setVersionCode(request.getVersionCode().trim().toUpperCase(Locale.ROOT));
    }

    private PriceList find(Long id) {
        return repository.findWithItemsById(id).orElseThrow(ResourceNotFoundException::new);
    }

    private void requireDraftAndVersion(PriceList list, Integer version) {
        if (list.getStatus() != PriceListStatus.DRAFT) throw new AppException(ErrorCode.PRICE_LIST_NOT_DRAFT);
        if (version == null || !version.equals(list.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
