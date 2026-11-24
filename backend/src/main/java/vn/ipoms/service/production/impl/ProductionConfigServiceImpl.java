package vn.ipoms.service.production.impl;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.production.SaveProductionStepRequest;
import vn.ipoms.dto.response.production.ProductionStageResponse;
import vn.ipoms.dto.response.production.ProductionStepResponse;
import vn.ipoms.entity.production.ProductionStep;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.ProductionStepRepository;
import vn.ipoms.service.production.ProductionConfigService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductionConfigServiceImpl implements ProductionConfigService {
    private final ProductionStageRepository stageRepository;
    private final ProductionStepRepository stepRepository;

    @Override
    public List<ProductionStageResponse> getStages() {
        Map<Long, List<ProductionStepResponse>> steps = stepRepository.findAllByOrderByStageIdAscSeqAsc().stream()
                .map(ProductionStepResponse::from)
                .collect(Collectors.groupingBy(ProductionStepResponse::getStageId));
        return stageRepository.findAllByOrderByStageNoAsc().stream()
                .map(stage -> ProductionStageResponse.from(stage, steps.getOrDefault(stage.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "ProductionStep", reasonArgument = 1, reasonRequired = false)
    public ProductionStepResponse addStep(Long stageId, SaveProductionStepRequest request) {
        var stage = stageRepository.findById(stageId).orElseThrow(ResourceNotFoundException::new);
        if (stepRepository.existsByStageIdAndNameIgnoreCase(stageId, request.getName().trim())) {
            throw new DuplicateResourceException("name", request.getName());
        }
        int seq = request.getSeq() == null ? stepRepository.findByStageIdOrderBySeqAsc(stageId).size() + 1 : request.getSeq();
        ProductionStep step = ProductionStep.builder().stage(stage).seq(seq).name(request.getName().trim())
                .stdMinutes(request.getStdMinutes()).qcStep(false).active(true).build();
        return ProductionStepResponse.from(stepRepository.saveAndFlush(step));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "ProductionStep", reasonArgument = 1, reasonRequired = false)
    public ProductionStepResponse updateStep(Long id, SaveProductionStepRequest request) {
        ProductionStep step = find(id);
        checkVersion(step, request.getVersion());
        if (stepRepository.existsByStageIdAndNameIgnoreCaseAndIdNot(step.getStage().getId(), request.getName().trim(), id)) {
            throw new DuplicateResourceException("name", request.getName());
        }
        step.setName(request.getName().trim());
        if (request.getSeq() != null) step.setSeq(request.getSeq());
        step.setStdMinutes(request.getStdMinutes());
        return ProductionStepResponse.from(stepRepository.saveAndFlush(step));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "ProductionStep", reasonArgument = 2, reasonRequired = false)
    public ProductionStepResponse setActive(Long id, boolean active, VersionActionRequest request) {
        ProductionStep step = find(id);
        checkVersion(step, request.getVersion());
        if (!active && step.isQcStep()) throw new AppException(ErrorCode.QC_STEP_REQUIRED);
        step.setActive(active);
        return ProductionStepResponse.from(stepRepository.saveAndFlush(step));
    }

    private ProductionStep find(Long id) {
        return stepRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
    }

    private void checkVersion(ProductionStep step, Integer version) {
        if (version == null || !version.equals(step.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
    }
}
