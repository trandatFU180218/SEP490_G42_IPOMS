package vn.ipoms.service.catalog.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse.ServiceRuleDto;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest.ServiceRuleInput;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.ServiceRule;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.mapper.catalog.AdditionalServiceMapper;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.ServiceGroupRepository;
import vn.ipoms.repository.catalog.ServiceRuleRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.AdditionalServiceService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdditionalServiceServiceImpl implements AdditionalServiceService {

    private final AdditionalServiceRepository additionalServiceRepository;
    private final LensProductRepository lensProductRepository;
    private final AdditionalServiceMapper additionalServiceMapper;
    private final ServiceGroupRepository serviceGroupRepository;
    private final ServiceRuleRepository serviceRuleRepository;
    private final LensTypeRepository lensTypeRepository;

    @Override
    public List<AdditionalServiceResponse> getAdditionalServices(Long lensProductId, boolean includeInactive) {
        List<AdditionalService> services;
        if (includeInactive) {
            if (!SecurityUtils.hasAuthority("CATALOG_MANAGE")) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            if (lensProductId != null) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            services = additionalServiceRepository.findAllByOrderByServiceGroupNameAscNameAsc();
        } else if (lensProductId == null) {
            services = additionalServiceRepository.findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE);
        } else {
            // The lens attributes are read from the database, never taken from the client.
            LensProduct lens = lensProductRepository.findByIdAndStatus(lensProductId, LensProductStatus.ACTIVE)
                    .orElseThrow(ResourceNotFoundException::new);
            boolean photochromic = lens.getColorFeature() != null
                    && lens.getColorFeature().isPhotochromic();
            services = additionalServiceRepository.findSelectableForLens(
                    ActiveStatus.ACTIVE,
                    lens.getLensType().getId(),
                    lens.getRefractiveIndex().getIndexValue(),
                    photochromic);
        }
        Map<Long, List<ServiceRuleDto>> rulesByServiceId = Map.of();
        if (includeInactive && !services.isEmpty()) {
            List<Long> serviceIds = services.stream()
                    .map(AdditionalService::getId)
                    .toList();

            rulesByServiceId = serviceRuleRepository
                    .findByAdditionalServiceIdInOrderByIdAsc(serviceIds)
                    .stream()
                    .collect(Collectors.groupingBy(
                            rule -> rule.getAdditionalService().getId(),
                            Collectors.mapping(this::toRuleDto, Collectors.toList())));
        }

        Map<Long, List<ServiceRuleDto>> savedRules = rulesByServiceId;
        return services.stream()
                .map(service -> {
                    AdditionalServiceResponse response = additionalServiceMapper.toResponse(service);
                    response.setRules(savedRules.getOrDefault(service.getId(), List.of()));
                    return response;
                })
                .toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "AdditionalService", reasonArgument = 0, reasonRequired = false)
    public AdditionalServiceResponse create(SaveAdditionalServiceRequest request) {
        ensureUnique(request, null);
        ensureMandatorySlot(request.isMandatoryOverLimit(), null);
        AdditionalService service = additionalServiceMapper.toEntity(request);
        service.setName(request.getName().trim());
        service.setServiceGroup(serviceGroupRepository.findById(request.getServiceGroupId())
                .orElseThrow(ResourceNotFoundException::new));
        service.setNote(trimToNull(request.getNote()));
        service.setStatus(ActiveStatus.ACTIVE);
        service.setCreatedBy(currentUserId());
        service.setUpdatedBy(currentUserId());
        AdditionalService saved = additionalServiceRepository.saveAndFlush(service);
        List<ServiceRule> rules = request.getRules() == null
                ? List.of() : saveRules(saved, request.getRules(), List.of());
        return toResponse(saved, rules);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "AdditionalService", reasonArgument = 1, reasonRequired = false)
    public AdditionalServiceResponse update(Long id, SaveAdditionalServiceRequest request) {
        AdditionalService service = additionalServiceRepository.findById(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (request.getVersion() == null || !request.getVersion().equals(service.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        ensureUnique(request, id);
        ensureMandatorySlot(request.isMandatoryOverLimit(), id);
        additionalServiceMapper.updateEntity(request, service);
        if (request.isTintTypeProvided() && request.getTintType() == null) {
            service.setTintType(null);
        }
        service.setServiceCode(request.getServiceCode());
        service.setName(request.getName().trim());
        service.setServiceGroup(serviceGroupRepository.findById(request.getServiceGroupId())
                .orElseThrow(ResourceNotFoundException::new));
        service.setRetailPrice(request.getRetailPrice());
        service.setPriceUnit(request.getPriceUnit());
        service.setMandatoryOverLimit(request.isMandatoryOverLimit());
        service.setMirrorCoating(request.isMirrorCoating());
        service.setNote(trimToNull(request.getNote()));
        service.setUpdatedBy(currentUserId());
        if (request.getRules() != null) {
            service.setUpdatedAt(DateTimeUtils.now());
        }
        AdditionalService saved = additionalServiceRepository.saveAndFlush(service);
        List<ServiceRule> rules = serviceRuleRepository
                .findByAdditionalServiceIdInOrderByIdAsc(List.of(id));
        if (request.getRules() != null) {
            rules = saveRules(saved, request.getRules(), rules);
        }
        return toResponse(saved, rules);
    }

    private List<ServiceRule> saveRules(
            AdditionalService service, List<ServiceRuleInput> inputs, List<ServiceRule> existingRules) {
        Map<Long, ServiceRule> remainingByLensType = new HashMap<>();
        for (ServiceRule rule : existingRules) {
            Long lensTypeId = rule.getLensType() == null ? null : rule.getLensType().getId();
            if (remainingByLensType.putIfAbsent(lensTypeId, rule) != null) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
        }

        Set<Long> seenLensTypes = new HashSet<>();
        List<ServiceRule> rulesToSave = new ArrayList<>();
        for (ServiceRuleInput input : inputs) {
            Long lensTypeId = input.lensTypeId();
            if (!seenLensTypes.add(lensTypeId)) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }

            ServiceRule rule = remainingByLensType.remove(lensTypeId);
            if (rule == null) {
                LensType lensType = lensTypeId == null ? null
                        : lensTypeRepository.findById(lensTypeId).orElseThrow(ResourceNotFoundException::new);
                rule = ServiceRule.builder()
                        .additionalService(service)
                        .lensType(lensType)
                        .build();
            }

            boolean photochromicAllowed = input.photochromicAllowed() == null
                    ? rule.isPhotochromicAllowed()
                    : input.photochromicAllowed();
            boolean photochromicRequired = input.photochromicRequired() == null
                    ? rule.isPhotochromicRequired()
                    : input.photochromicRequired();
            if (photochromicRequired && !photochromicAllowed) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }

            rule.setPhotochromicAllowed(photochromicAllowed);
            rule.setPhotochromicRequired(photochromicRequired);
            rule.setMinIndexValue(input.minIndexValue());
            rulesToSave.add(rule);
        }

        serviceRuleRepository.deleteAll(remainingByLensType.values());
        return serviceRuleRepository.saveAll(rulesToSave);
    }

    private AdditionalServiceResponse toResponse(AdditionalService service, List<ServiceRule> rules) {
        AdditionalServiceResponse response = additionalServiceMapper.toResponse(service);
        response.setRules(rules.stream().map(this::toRuleDto).toList());
        return response;
    }

    private ServiceRuleDto toRuleDto(ServiceRule rule) {
        Long lensTypeId = rule.getLensType() == null ? null : rule.getLensType().getId();
        return new ServiceRuleDto(
                lensTypeId,
                rule.getMinIndexValue(),
                rule.isPhotochromicAllowed(),
                rule.isPhotochromicRequired());
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.DEACTIVATE, entity = "AdditionalService", reasonArgument = 2, reasonRequired = false)
    public void deactivate(Long id, Integer version, String reason) {
        AdditionalService service = additionalServiceRepository.findById(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (!version.equals(service.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        if (service.isMandatoryOverLimit() && service.getStatus() == ActiveStatus.ACTIVE) {
            throw new AppException(ErrorCode.MANDATORY_SERVICE_PROTECTED);
        }
        service.setStatus(ActiveStatus.INACTIVE);
        service.setUpdatedBy(currentUserId());
        additionalServiceRepository.saveAndFlush(service);
    }

    private void ensureUnique(SaveAdditionalServiceRequest request, Long id) {
        boolean duplicateCode = id == null
                ? additionalServiceRepository.existsByServiceCode(request.getServiceCode())
                : additionalServiceRepository.existsByServiceCodeAndIdNot(request.getServiceCode(), id);
        if (duplicateCode) {
            throw new DuplicateResourceException("serviceCode", request.getServiceCode());
        }
        boolean duplicateName = id == null
                ? additionalServiceRepository.existsByNameIgnoreCase(request.getName().trim())
                : additionalServiceRepository.existsByNameIgnoreCaseAndIdNot(request.getName().trim(), id);
        if (duplicateName) {
            throw new DuplicateResourceException("name", request.getName().trim());
        }
    }

    private void ensureMandatorySlot(boolean mandatory, Long currentId) {
        if (!mandatory) {
            return;
        }
        additionalServiceRepository.findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE)
                .filter(existing -> currentId == null || !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new AppException(ErrorCode.MANDATORY_SERVICE_EXISTS);
                });
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
