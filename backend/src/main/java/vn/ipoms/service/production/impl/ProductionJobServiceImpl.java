package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.RxOrderStageId;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductionJobServiceImpl implements ProductionJobService {

    private final ProductionJobRepository productionJobRepository;
    private final JobLensRepository jobLensRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;
    private final RxOrderStageRepository rxOrderStageRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEyeRepository orderEyeRepository;
    private final UserRepository userRepository;
    private final BlankRepository blankRepository;
    private final OrderStateMachineService orderStateMachineService;

    @Override
    @Transactional
    public ProductionJob approveAndCreateJob(Long orderItemId, String jobNo, Long routeId, List<Long> stageIds, Long labLeaderUserId) {
        return approveAndCreateJob(orderItemId, jobNo, null, routeId, stageIds, labLeaderUserId);
    }

    @Override
    @Transactional
    public ProductionJob approveAndCreateJob(Long orderItemId, String jobNo, Long blankId, Long routeId, List<Long> stageIds, Long labLeaderUserId) {
        OrderItem item = orderItemRepository.findById(orderItemId)
                .orElseThrow(ResourceNotFoundException::new);
        RxOrder order = item.getRxOrder();

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        // Resolve selected coded blank or fallback compatible blank for this lens product
        Blank blank;
        if (blankId != null) {
            blank = blankRepository.findById(blankId)
                    .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "Select a suggested coded blank."));
        } else {
            blank = blankRepository.findCompatibleBlanks(item.getLensProduct().getId()).stream()
                    .findFirst()
                    .orElseGet(() -> blankRepository.findAll().stream().findFirst()
                            .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "No blank found in catalog for this lens product")));
        }

        // Create ProductionJob (ORIGINAL)
        ProductionJob job = ProductionJob.builder()
                .orderItem(item)
                .jobNo(jobNo)
                .attemptNo(1)
                .attemptType(AttemptType.ORIGINAL)
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build();

        ProductionJob savedJob = productionJobRepository.save(job);

        // Create JobLens for each eye
        List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(orderItemId);
        for (OrderEye eye : eyes) {
            JobLens lens = JobLens.builder()
                    .productionJob(savedJob)
                    .orderEye(eye)
                    .blank(blank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build();
            jobLensRepository.save(lens);
        }

        // Determine stages for this order/job
        List<ProductionStage> targetStages = new ArrayList<>();
        if (stageIds != null && !stageIds.isEmpty()) {
            for (Long sId : stageIds) {
                ProductionStage st = productionStageRepository.findById(sId)
                        .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Stage not found: " + sId));
                targetStages.add(st);
            }
            // Save to rx_order_stage if not yet populated
            if (!rxOrderStageRepository.existsByIdRxOrderId(order.getId())) {
                for (ProductionStage st : targetStages) {
                    RxOrderStage orderStage = RxOrderStage.builder()
                            .id(new RxOrderStageId(order.getId(), st.getId()))
                            .rxOrder(order)
                            .stage(st)
                            .setBy(labLeader)
                            .build();
                    rxOrderStageRepository.save(orderStage);
                }
            }
        } else {
            List<RxOrderStage> existingStages = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(order.getId());
            if (!existingStages.isEmpty()) {
                targetStages = new ArrayList<>(existingStages.stream().map(RxOrderStage::getStage).toList());
            } else {
                // Default stages: 1, 2, 3, 5 mandatory; 4 if coating.hasArCoat
                boolean hasArCoat = item.getLensProduct().getCoating() != null && item.getLensProduct().getCoating().isHasArCoat();
                List<Integer> defaultNos = hasArCoat ? List.of(1, 2, 3, 4, 5) : List.of(1, 2, 3, 5);
                for (Integer sNo : defaultNos) {
                    productionStageRepository.findByStageNo(sNo).ifPresent(targetStages::add);
                }
                for (ProductionStage st : targetStages) {
                    RxOrderStage orderStage = RxOrderStage.builder()
                            .id(new RxOrderStageId(order.getId(), st.getId()))
                            .rxOrder(order)
                            .stage(st)
                            .setBy(labLeader)
                            .build();
                    rxOrderStageRepository.save(orderStage);
                }
            }
        }

        // Sort by stage_no to ensure sequential execution
        targetStages.sort(Comparator.comparingInt(ProductionStage::getStageNo));
        int seq = 1;
        for (ProductionStage stage : targetStages) {
            StageExecution exec = StageExecution.builder()
                    .productionJob(savedJob)
                    .stage(stage)
                    .seq(seq++)
                    .status(StageExecutionStatus.NOT_STARTED)
                    .build();
            stageExecutionRepository.save(exec);
        }

        // Transition order status to READY_FOR_PRODUCTION (Worker first scan moves it to IN_PROCESS)
        orderStateMachineService.transition(order.getId(), OrderStatusCode.READY_FOR_PRODUCTION, "Job assigned: " + jobNo, labLeaderUserId);

        return savedJob;
    }

    @Override
    @Transactional
    public ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long labLeaderUserId) {
        return createRemakeJob(parentJobId, jobNo, null, null, StageExecutionPolicy.EYE_BOTH, false, labLeaderUserId);
    }

    @Override
    @Transactional
    public ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long blankId, List<Long> stageIds, Long labLeaderUserId) {
        return createRemakeJob(parentJobId, jobNo, blankId, stageIds, StageExecutionPolicy.EYE_BOTH, false, labLeaderUserId);
    }

    @Override
    @Transactional
    public ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long blankId, List<Long> stageIds, String eye, boolean keepParentActive, Long labLeaderUserId) {
        ProductionJob parentJob = productionJobRepository.findById(parentJobId)
                .orElseThrow(ResourceNotFoundException::new);

        String targetEye = StageExecutionPolicy.normalizeEye(eye, StageExecutionPolicy.EYE_BOTH);

        // Deactivate superseded active jobs to avoid duplicate active_job_key while preserving sibling active jobs for the other eye.
        List<ProductionJob> allJobs = productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(parentJob.getOrderItem().getId());
        for (ProductionJob pj : allJobs) {
            if (!pj.isJobActive()) {
                continue;
            }
            if (StageExecutionPolicy.EYE_BOTH.equals(targetEye)) {
                pj.setJobActive(false);
                pj.setStatus(ProductionJobStatus.STOPPED);
                productionJobRepository.save(pj);
            } else if (pj.getId().equals(parentJob.getId()) && !keepParentActive) {
                pj.setJobActive(false);
                pj.setStatus(ProductionJobStatus.STOPPED);
                productionJobRepository.save(pj);
            }
        }
        productionJobRepository.flush();

        int maxAttempt = allJobs.stream()
                .mapToInt(ProductionJob::getAttemptNo)
                .max()
                .orElse(parentJob.getAttemptNo());
        int nextAttempt = maxAttempt + 1;

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        // Create new Remake job
        ProductionJob remakeJob = ProductionJob.builder()
                .orderItem(parentJob.getOrderItem())
                .jobNo(jobNo)
                .attemptNo(nextAttempt)
                .attemptType(AttemptType.REMAKE)
                .parentJob(parentJob)
                // A remake during a warranty rework stays linked to its request (several jobs per request).
                .warrantyRequest(parentJob.getWarrantyRequest())
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build();

        ProductionJob savedRemakeJob = productionJobRepository.save(remakeJob);

        // Resolve blank from specified blankId, parent lenses or compatible
        Blank defaultBlank = null;
        if (blankId != null) {
            defaultBlank = blankRepository.findById(blankId).orElse(null);
        }
        if (defaultBlank == null) {
            List<JobLens> parentLenses = jobLensRepository.findByProductionJobId(parentJobId);
            defaultBlank = parentLenses.stream()
                    .filter(l -> StageExecutionPolicy.matchesEye(l, targetEye) && l.getBlank() != null)
                    .map(JobLens::getBlank)
                    .findFirst()
                    .orElseGet(() -> parentLenses.isEmpty() || parentLenses.get(0).getBlank() == null
                            ? blankRepository.findCompatibleBlanks(parentJob.getOrderItem().getLensProduct().getId()).stream().findFirst().orElse(null)
                            : parentLenses.get(0).getBlank());
        }

        // Re-create JobLens only for the selected eye(s) to remake
        List<OrderEye> allOrderEyes = orderEyeRepository.findByOrderItemId(parentJob.getOrderItem().getId());
        List<OrderEye> selectedEyes = allOrderEyes.stream()
                .filter(e -> StageExecutionPolicy.EYE_BOTH.equals(targetEye)
                        || (e.getSide() != null && targetEye.equalsIgnoreCase(e.getSide().name())))
                .toList();
        if (selectedEyes.isEmpty()) {
            selectedEyes = allOrderEyes;
        }
        for (OrderEye orderEye : selectedEyes) {
            JobLens lens = JobLens.builder()
                    .productionJob(savedRemakeJob)
                    .orderEye(orderEye)
                    .blank(defaultBlank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build();
            jobLensRepository.save(lens);
        }

        // Initialize StageExecution from stageIds if provided, else deduplicated parent job's stages or order's stages
        if (stageIds != null && !stageIds.isEmpty()) {
            int seq = 1;
            for (Long sId : stageIds) {
                ProductionStage ps = productionStageRepository.findById(sId).orElse(null);
                if (ps != null) {
                    StageExecution exec = StageExecution.builder()
                            .productionJob(savedRemakeJob)
                            .stage(ps)
                            .seq(seq++)
                            .eye(targetEye)
                            .status(StageExecutionStatus.NOT_STARTED)
                            .build();
                    stageExecutionRepository.save(exec);
                }
            }
        } else {
            // One row per stage: the parent's current run for the eye being remade.
            List<StageExecution> parentExecs = StageExecutionPolicy.currentRows(
                    stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(parentJobId), targetEye);
            if (!parentExecs.isEmpty()) {
                for (StageExecution pe : parentExecs) {
                    StageExecution exec = StageExecution.builder()
                            .productionJob(savedRemakeJob)
                            .stage(pe.getStage())
                            .seq(pe.getSeq())
                            .eye(targetEye)
                            .status(StageExecutionStatus.NOT_STARTED)
                            .build();
                    stageExecutionRepository.save(exec);
                }
            } else {
                List<RxOrderStage> orderStages = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(parentJob.getOrderItem().getRxOrder().getId());
                int seq = 1;
                for (RxOrderStage os : orderStages) {
                    StageExecution exec = StageExecution.builder()
                            .productionJob(savedRemakeJob)
                            .stage(os.getStage())
                            .seq(seq++)
                            .eye(targetEye)
                            .status(StageExecutionStatus.NOT_STARTED)
                            .build();
                    stageExecutionRepository.save(exec);
                }
            }
        }

        return savedRemakeJob;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductionJob getJobDetail(Long jobId) {
        return productionJobRepository.findById(jobId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobLens> getJobLenses(Long jobId) {
        return jobLensRepository.findByProductionJobId(jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StageExecution> getJobStageExecutions(Long jobId) {
        return stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductionStage> getAllStages() {
        return productionStageRepository.findAllByOrderByStageNoAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductionJob> searchJobs(Specification<ProductionJob> spec, Pageable pageable) {
        return productionJobRepository.findAll(spec, pageable);
    }
}
