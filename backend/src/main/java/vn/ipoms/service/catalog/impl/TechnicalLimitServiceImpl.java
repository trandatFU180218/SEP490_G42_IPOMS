package vn.ipoms.service.catalog.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.request.catalog.SaveTechnicalLimitRequest;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.mapper.catalog.TechnicalLimitMapper;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.catalog.TechnicalLimitService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechnicalLimitServiceImpl implements TechnicalLimitService {

    private final TechnicalLimitRepository repository;
    private final LensTypeRepository lensTypeRepository;
    private final RefractiveIndexRepository refractiveIndexRepository;
    private final LensDesignRepository lensDesignRepository;
    private final TechnicalLimitMapper technicalLimitMapper;

    @Override
    public List<TechnicalLimitResponse> getActiveLimits() {
        return repository.findAllActive().stream()
                .map(technicalLimitMapper::toResponse)
                .toList();
    }

    @Override
    public List<TechnicalLimitResponse> getAll() {
        return repository.findAllByOrderByLensTypeIdAscRefractiveIndexIdAscLensDesignIdAsc().stream()
                .map(technicalLimitMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "TechnicalLimit", reasonArgument = 0, reasonRequired = false)
    public TechnicalLimitResponse create(SaveTechnicalLimitRequest request) {
        validateRanges(request);
        ensureUnique(request, null);
        TechnicalLimit limit = technicalLimitMapper.toEntity(request);
        applyRelations(limit, request);
        limit.setUpdatedBy(currentUserId());
        return technicalLimitMapper.toResponse(repository.saveAndFlush(limit));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "TechnicalLimit", reasonArgument = 1, reasonRequired = false)
    public TechnicalLimitResponse update(Long id, SaveTechnicalLimitRequest request) {
        TechnicalLimit limit = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (request.getVersion() == null || !request.getVersion().equals(limit.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        validateRanges(request);
        ensureUnique(request, id);
        technicalLimitMapper.updateEntity(request, limit);
        applyRelations(limit, request);
        limit.setUpdatedBy(currentUserId());
        return technicalLimitMapper.toResponse(repository.saveAndFlush(limit));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.DEACTIVATE, entity = "TechnicalLimit", reasonArgument = 2, reasonRequired = false)
    public void deactivate(Long id, Integer version, String reason) {
        TechnicalLimit limit = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!version.equals(limit.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        limit.setActive(false);
        limit.setUpdatedBy(currentUserId());
        repository.saveAndFlush(limit);
    }

    private void validateRanges(SaveTechnicalLimitRequest request) {
        if (request.getSphMin().compareTo(request.getSphMax()) > 0
                || request.getCylMin().compareTo(request.getCylMax()) > 0
                || request.getMcomp().signum() <= 0) {
            throw new AppException(ErrorCode.INVALID_TECHNICAL_LIMIT_RANGE);
        }
    }

    private void ensureUnique(SaveTechnicalLimitRequest request, Long id) {
        boolean exists = id == null
                ? repository.existsByLensTypeIdAndRefractiveIndexIdAndLensDesignIdAndActiveTrue(
                        request.getLensTypeId(), request.getRefractiveIndexId(), request.getLensDesignId())
                : repository.existsByLensTypeIdAndRefractiveIndexIdAndLensDesignIdAndActiveTrueAndIdNot(
                        request.getLensTypeId(), request.getRefractiveIndexId(), request.getLensDesignId(), id);
        if (exists) {
            throw new AppException(ErrorCode.TECHNICAL_LIMIT_CONFLICT);
        }
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    private void applyRelations(TechnicalLimit limit, SaveTechnicalLimitRequest request) {
        limit.setLensType(lensTypeRepository.findById(request.getLensTypeId())
                .orElseThrow(ResourceNotFoundException::new));
        limit.setRefractiveIndex(refractiveIndexRepository.findById(request.getRefractiveIndexId())
                .orElseThrow(ResourceNotFoundException::new));
        limit.setLensDesign(request.getLensDesignId() == null ? null
                : lensDesignRepository.findById(request.getLensDesignId())
                .orElseThrow(ResourceNotFoundException::new));
    }
}
