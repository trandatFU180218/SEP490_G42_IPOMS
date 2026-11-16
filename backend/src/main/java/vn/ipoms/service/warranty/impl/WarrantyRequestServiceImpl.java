package vn.ipoms.service.warranty.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.warranty.WarrantyRequestService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WarrantyRequestServiceImpl implements WarrantyRequestService {

    private final WarrantyRequestRepository warrantyRequestRepository;
    private final OrderItemRepository orderItemRepository;
    private final DefectGroupRepository defectGroupRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final ProductionJobRepository productionJobRepository;
    private final JobLensRepository jobLensRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final RxOrderStageRepository rxOrderStageRepository;
    private final OrderEyeRepository orderEyeRepository;
    private final BlankRepository blankRepository;
    private final CodeGeneratorService codeGeneratorService;

    @Override
    @Transactional
    public WarrantyRequest submitClaim(Long orderItemId, WarrantyEye eye, Long defectGroupId, String description, Long requestedByUserId) {
        OrderItem item = orderItemRepository.findById(orderItemId)
                .orElseThrow(ResourceNotFoundException::new);

        DefectGroup defectGroup = defectGroupRepository.findById(defectGroupId)
                .orElseThrow(ResourceNotFoundException::new);

        User requestedBy = userRepository.findById(requestedByUserId)
                .orElseThrow(ResourceNotFoundException::new);

        String requestCode = codeGeneratorService.generateWarrantyRequestCode();

        WarrantyRequest claim = WarrantyRequest.builder()
                .requestCode(requestCode)
                .orderItem(item)
                .eye(eye)
                .defectGroup(defectGroup)
                .description(description)
                .oldLensStatus(OldLensStatus.NOT_SENT)
                .requestStatus(WarrantyRequestStatus.SUBMITTED)
                .requestedBy(requestedBy)
                .build();

        return warrantyRequestRepository.save(claim);
    }

    @Override
    @Transactional
    public WarrantyRequest csAcceptClaim(Long requestId, Long csUserId) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getRequestStatus() != WarrantyRequestStatus.SUBMITTED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Claim is not in submitted status");
        }

        User csUser = userRepository.findById(csUserId)
                .orElseThrow(ResourceNotFoundException::new);

        claim.setRequestStatus(WarrantyRequestStatus.ACCEPTED);
        claim.setProcessingStatus(WarrantyProcessingStatus.AWAITING_QC);
        claim.setReceivedBy(csUser);
        claim.setReceivedAt(LocalDateTime.now());

        return warrantyRequestRepository.save(claim);
    }

    @Override
    @Transactional
    public WarrantyRequest csRejectClaim(Long requestId, String rejectReason, Long csUserId) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (rejectReason == null || rejectReason.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Reject reason is required");
        }

        claim.setRequestStatus(WarrantyRequestStatus.REJECTED_BY_CS);
        claim.setCsRejectReason(rejectReason);
        claim.setClosedAt(LocalDateTime.now());

        return warrantyRequestRepository.save(claim);
    }

    @Override
    @Transactional
    public WarrantyRequest qcInspectClaim(Long requestId, String qcConclusion, String faultAttribution, boolean agreedWithLabLeader, WarrantyResult result, Long qcEmployeeId) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getProcessingStatus() != WarrantyProcessingStatus.AWAITING_QC) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Claim is not awaiting QC inspection");
        }

        Employee qc = null;
        if (qcEmployeeId != null) {
            qc = employeeRepository.findById(qcEmployeeId)
                    .or(() -> employeeRepository.findByUserId(qcEmployeeId))
                    .orElse(null);
        }
        if (qc == null) {
            qc = employeeRepository.findAll().stream().findFirst().orElseThrow(ResourceNotFoundException::new);
        }

        claim.setQcConclusion(qcConclusion);
        claim.setFaultAttribution(faultAttribution);
        claim.setAgreedWithLabLeader(agreedWithLabLeader);
        claim.setWarrantyResult(result);
        claim.setQcBy(qc);
        claim.setQcAt(LocalDateTime.now());

        if (result == WarrantyResult.FREE) {
            claim.setProcessingStatus(WarrantyProcessingStatus.APPROVED_FREE);
        } else if (result == WarrantyResult.CHARGEABLE) {
            claim.setProcessingStatus(WarrantyProcessingStatus.CHARGEABLE);
        } else {
            claim.setProcessingStatus(WarrantyProcessingStatus.REJECTED);
            claim.setClosedAt(LocalDateTime.now());
        }

        return warrantyRequestRepository.save(claim);
    }

    @Override
    @Transactional
    public ProductionJob approveWarrantyRemake(Long requestId, String newJobNo, Long labLeaderUserId) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getProcessingStatus() != WarrantyProcessingStatus.APPROVED_FREE &&
            claim.getProcessingStatus() != WarrantyProcessingStatus.CHARGEABLE) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Claim is not approved for warranty remake");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        // Find active job to obtain the route
        List<ProductionJob> jobs = productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(claim.getOrderItem().getId());
        if (jobs.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "No previous production job found for this order item");
        }
        ProductionJob latestJob = jobs.get(jobs.size() - 1);

        ProductionJob warrantyRemakeJob = ProductionJob.builder()
                .orderItem(claim.getOrderItem())
                .jobNo(newJobNo)
                .attemptNo(latestJob.getAttemptNo() + 1)
                .attemptType(AttemptType.WARRANTY_REMAKE)
                .warrantyRequest(claim)
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build();

        ProductionJob savedJob = productionJobRepository.save(warrantyRemakeJob);

        // Resolve blank from latest job lenses or compatible
        List<JobLens> parentLenses = jobLensRepository.findByProductionJobId(latestJob.getId());
        Blank defaultBlank = parentLenses.isEmpty() || parentLenses.get(0).getBlank() == null
                ? blankRepository.findCompatibleBlanks(claim.getOrderItem().getLensProduct().getId()).stream().findFirst().orElse(null)
                : parentLenses.get(0).getBlank();

        // Create JobLens
        List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(claim.getOrderItem().getId());
        for (OrderEye eye : eyes) {
            JobLens lens = JobLens.builder()
                    .productionJob(savedJob)
                    .orderEye(eye)
                    .blank(defaultBlank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build();
            jobLensRepository.save(lens);
        }

        // Initialize StageExecution from parent job or order stages
        List<StageExecution> parentStages = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(latestJob.getId());
        if (!parentStages.isEmpty()) {
            for (StageExecution pe : parentStages) {
                StageExecution exec = StageExecution.builder()
                        .productionJob(savedJob)
                        .stage(pe.getStage())
                        .seq(pe.getSeq())
                        .status(StageExecutionStatus.NOT_STARTED)
                        .build();
                stageExecutionRepository.save(exec);
            }
        } else {
            List<RxOrderStage> orderStages = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(claim.getOrderItem().getRxOrder().getId());
            int seq = 1;
            for (RxOrderStage os : orderStages) {
                StageExecution exec = StageExecution.builder()
                        .productionJob(savedJob)
                        .stage(os.getStage())
                        .seq(seq++)
                        .status(StageExecutionStatus.NOT_STARTED)
                        .build();
                stageExecutionRepository.save(exec);
            }
        }

        claim.setProcessingStatus(WarrantyProcessingStatus.IN_PRODUCTION);
        claim.setReleasedBy(labLeader);
        claim.setReleasedAt(LocalDateTime.now());
        warrantyRequestRepository.save(claim);

        return savedJob;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WarrantyRequest> searchRequests(Specification<WarrantyRequest> spec, Pageable pageable) {
        return warrantyRequestRepository.findAll(spec, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyRequest getRequestDetail(Long requestId) {
        return warrantyRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(ResourceNotFoundException::new);
    }
}
