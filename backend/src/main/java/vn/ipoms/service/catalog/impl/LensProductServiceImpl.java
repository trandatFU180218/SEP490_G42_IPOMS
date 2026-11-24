package vn.ipoms.service.catalog.impl;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.SaveLensProductRequest;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.catalog.LensProductMapper;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.catalog.ColorFeatureRepository;
import vn.ipoms.repository.catalog.LensColorRepository;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensMaterialRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.LensProductSpecification;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.VisionZoneRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.LensProductService;
import vn.ipoms.dto.request.catalog.LensProductFilter;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LensProductServiceImpl implements LensProductService {

    private final LensProductRepository lensProductRepository;
    private final LensProductMapper lensProductMapper;
    private final BrandRepository brandRepository;
    private final LensTypeRepository lensTypeRepository;
    private final LensDesignRepository lensDesignRepository;
    private final VisionZoneRepository visionZoneRepository;
    private final RefractiveIndexRepository refractiveIndexRepository;
    private final LensMaterialRepository lensMaterialRepository;
    private final CoatingRepository coatingRepository;
    private final LensColorRepository lensColorRepository;
    private final ColorFeatureRepository colorFeatureRepository;
    private final LensBlankConversionRepository conversionRepository;

    /** One query: the entity graph of the repository fetches every relation shown. */
    @Override
    public List<LensProductResponse> getLensProducts() {
        return lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public PageResponse<LensProductResponse> getAdminLensProducts(String keyword,
                                                                  LensProductStatus status,
                                                                  Pageable pageable) {
        Specification<LensProduct> spec = Specification.where(LensProductSpecification.keyword(keyword))
                .and(LensProductSpecification.status(status));
        return PageResponse.from(lensProductRepository.findAll(spec, pageable), this::toResponse);
    }

    @Override
    public PageResponse<LensProductResponse> search(LensProductFilter filter, Pageable pageable) {
        var page = lensProductRepository.findAll(LensProductSpecification.from(filter), pageable)
                .map(this::toResponse);
        if (filter.getAvailability() == null) return PageResponse.from(page);
        var matches = page.getContent().stream()
                .filter(r -> filter.getAvailability().equalsIgnoreCase(r.getAvailability())).toList();
        return new PageResponse<>(matches, page.getNumber(), page.getSize(), matches.size(),
                matches.isEmpty() ? 0 : 1, true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "LensProduct", reasonArgument = 0, reasonRequired = false)
    public LensProductResponse create(SaveLensProductRequest request) {
        String daisyCode = request.getDaisyCode().trim();
        if (lensProductRepository.existsByDaisyCodeIgnoreCase(daisyCode)) {
            throw new DuplicateResourceException("daisyCode", daisyCode);
        }
        Long actorId = SecurityUtils.getCurrentUserId().orElse(null);
        LensProduct product = lensProductMapper.toEntity(request);
        product.setDaisyCode(daisyCode);
        product.setCatalogImport(null);
        product.setCreatedBy(actorId);
        product.setUpdatedBy(actorId);
        applyRequest(product, request);
        return toResponse(lensProductRepository.saveAndFlush(product));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "LensProduct", reasonArgument = 1, reasonRequired = false)
    public LensProductResponse update(Long id, SaveLensProductRequest request) {
        LensProduct product = getProduct(id);
        checkVersion(product, request.getVersion());
        String daisyCode = request.getDaisyCode().trim();
        if (lensProductRepository.existsByDaisyCodeIgnoreCaseAndIdNot(daisyCode, id)) {
            throw new DuplicateResourceException("daisyCode", daisyCode);
        }
        product.setDaisyCode(daisyCode);
        product.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        applyRequest(product, request);
        return toResponse(lensProductRepository.saveAndFlush(product));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.ACTIVATE, entity = "LensProduct", reasonArgument = 2, reasonRequired = false)
    public LensProductResponse activate(Long id, Integer version, String reason) {
        LensProduct product = getProduct(id);
        checkVersion(product, version);
        product.setStatus(LensProductStatus.ACTIVE);
        product.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        return toResponse(lensProductRepository.saveAndFlush(product));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.DEACTIVATE, entity = "LensProduct", reasonArgument = 2, reasonRequired = false)
    public LensProductResponse deactivate(Long id, Integer version, String reason) {
        LensProduct product = getProduct(id);
        checkVersion(product, version);
        product.setStatus(LensProductStatus.INACTIVE);
        product.setUpdatedBy(SecurityUtils.getCurrentUserId().orElse(null));
        return toResponse(lensProductRepository.saveAndFlush(product));
    }

    private void applyRequest(LensProduct product, SaveLensProductRequest request) {
        lensProductMapper.updateEntity(request, product);
        product.setDaisyCode(request.getDaisyCode().trim());
        product.setNameDaisy(request.getNameDaisy().trim());
        product.setLwCode(trimToNull(request.getLwCode()));
        product.setBrand(brandRepository.findById(request.getBrandId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setLensType(lensTypeRepository.findById(request.getLensTypeId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setLensDesign(lensDesignRepository.findById(request.getLensDesignId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setVisionZone(visionZoneRepository.findById(request.getVisionZoneId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setRefractiveIndex(refractiveIndexRepository.findById(request.getRefractiveIndexId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setLensMaterial(lensMaterialRepository.findById(request.getLensMaterialId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setCoating(coatingRepository.findById(request.getCoatingId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setLensColor(request.getLensColorId() == null ? null
                : lensColorRepository.findById(request.getLensColorId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setColorFeature(request.getColorFeatureId() == null ? null
                : colorFeatureRepository.findById(request.getColorFeatureId())
                .orElseThrow(ResourceNotFoundException::new));
        product.setRetailPricePair(request.getRetailPricePair());
        product.setRetailPricePiece(request.getRetailPricePiece());
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        } else if (product.getStatus() != LensProductStatus.INACTIVE || product.getId() == null) {
            product.setStatus(availableStatus(product));
        }
    }

    private LensProductStatus availableStatus(LensProduct product) {
        return product.getRetailPricePair() == null && product.getRetailPricePiece() == null
                ? LensProductStatus.HIDDEN : LensProductStatus.ACTIVE;
    }

    private LensProductResponse toResponse(LensProduct product) {
        LensProductResponse response = lensProductMapper.toResponse(product);
        long blankCount = product.getId() == null ? 0 : conversionRepository.countCurrentByLensId(product.getId());
        List<String> reasons = new ArrayList<>();
        if (product.getStatus() != LensProductStatus.ACTIVE) reasons.add("NOT_ACTIVE");
        if (product.getRetailPricePair() == null && product.getRetailPricePiece() == null) reasons.add("NO_PRICE");
        if (blankCount == 0) reasons.add("NO_BLANK");
        response.setBlankCount(blankCount);
        response.setUnavailableReasons(reasons);
        response.setAvailability(reasons.isEmpty() ? "AVAILABLE" : "UNAVAILABLE");
        response.setPriceListVersion(null); // PENDING: V11 current-price columns do not keep a source price-list FK.
        return response;
    }

    private LensProduct getProduct(Long id) {
        return lensProductRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
    }

    private void checkVersion(LensProduct product, Integer expectedVersion) {
        if (expectedVersion == null || !expectedVersion.equals(product.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
