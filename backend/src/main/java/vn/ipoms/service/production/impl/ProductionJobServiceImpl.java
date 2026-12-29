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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
        // 1. Tải dữ liệu & kiểm tra điều kiện hợp lệ
        OrderItem item = orderItemRepository.findById(orderItemId)
                .orElseThrow(ResourceNotFoundException::new);
        RxOrder order = item.getRxOrder();
        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);
        Blank blank = resolveApprovedBlank(item, blankId);

        // 2. Thực thi: tạo JOB, tròng kính của JOB, công đoạn của đơn/JOB, chuyển trạng thái đơn
        ProductionJob savedJob = productionJobRepository.save(ProductionJob.builder()
                .orderItem(item)
                .jobNo(jobNo)
                .attemptNo(1)
                .attemptType(AttemptType.ORIGINAL)
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build());

        for (OrderEye eye : orderEyeRepository.findByOrderItemId(orderItemId)) {
            jobLensRepository.save(JobLens.builder()
                    .productionJob(savedJob)
                    .orderEye(eye)
                    .blank(blank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build());
        }

        List<ProductionStage> targetStages = resolveAndPersistOrderStages(order, item, stageIds, labLeader);
        targetStages.sort(Comparator.comparingInt(ProductionStage::getStageNo));
        int seq = 1;
        for (ProductionStage stage : targetStages) {
            stageExecutionRepository.save(StageExecution.builder()
                    .productionJob(savedJob)
                    .stage(stage)
                    .seq(seq++)
                    .status(StageExecutionStatus.NOT_STARTED)
                    .build());
        }

        orderStateMachineService.transition(
                order.getId(), OrderStatusCode.READY_FOR_PRODUCTION, "Job assigned: " + jobNo, labLeaderUserId);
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

        List<ProductionJob> allJobs = productionJobRepository
                .findByOrderItemIdOrderByAttemptNoAsc(parentJob.getOrderItem().getId());
        int nextAttempt = deactivateSupersededJobs(allJobs, parentJob, targetEye, keepParentActive) + 1;

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob savedRemakeJob = productionJobRepository.save(ProductionJob.builder()
                .orderItem(parentJob.getOrderItem())
                .jobNo(jobNo)
                .attemptNo(nextAttempt)
                .attemptType(AttemptType.REMAKE)
                .parentJob(parentJob)
                .warrantyRequest(parentJob.getWarrantyRequest())
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build());

        Blank defaultBlank = resolveRemakeBlank(parentJob, blankId, targetEye);
        for (OrderEye orderEye : selectRemakeEyes(parentJob.getOrderItem().getId(), targetEye)) {
            jobLensRepository.save(JobLens.builder()
                    .productionJob(savedRemakeJob)
                    .orderEye(orderEye)
                    .blank(defaultBlank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build());
        }

        // UC-LL-05: Remake sẽ chạy lại toàn bộ tuyến công đoạn của đơn hàng từ công đoạn 1 (rx_order_stage).
        List<ProductionStage> route = resolveRemakeStages(parentJob, stageIds);
        int seq = 1;
        for (ProductionStage stage : route) {
            stageExecutionRepository.save(StageExecution.builder()
                    .productionJob(savedRemakeJob)
                    .stage(stage)
                    .seq(seq++)
                    .eye(targetEye)
                    .status(StageExecutionStatus.NOT_STARTED)
                    .build());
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

    private Blank resolveApprovedBlank(OrderItem item, Long blankId) {
        if (blankId != null) {
            return blankRepository.findById(blankId)
                    .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "Select a suggested coded blank."));
        }
        List<Blank> compatible = blankRepository.findCompatibleBlanks(item.getLensProduct().getId());
        if (compatible.isEmpty()) {
            throw new AppException(ErrorCode.NO_SUGGESTED_BLANK);
        }
        return compatible.get(0);
    }

    private List<ProductionStage> resolveAndPersistOrderStages(
            RxOrder order, OrderItem item, List<Long> stageIds, User labLeader) {
        List<ProductionStage> targetStages = new ArrayList<>();
        if (stageIds != null && !stageIds.isEmpty()) {
            for (Long sId : stageIds) {
                ProductionStage st = productionStageRepository.findById(sId)
                        .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Stage not found: " + sId));
                targetStages.add(st);
            }
            if (!rxOrderStageRepository.existsByIdRxOrderId(order.getId())) {
                saveOrderStages(order, targetStages, labLeader);
            }
            return targetStages;
        }

        List<RxOrderStage> existing = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(order.getId());
        if (!existing.isEmpty()) {
            for (RxOrderStage os : existing) {
                targetStages.add(os.getStage());
            }
            return targetStages;
        }

        boolean hasArCoat = item.getLensProduct().getCoating() != null && item.getLensProduct().getCoating().isHasArCoat();
        List<Integer> defaultNos = hasArCoat ? List.of(1, 2, 3, 4, 5) : List.of(1, 2, 3, 5);
        for (Integer sNo : defaultNos) {
            productionStageRepository.findByStageNo(sNo).ifPresent(targetStages::add);
        }
        saveOrderStages(order, targetStages, labLeader);
        return targetStages;
    }

    private void saveOrderStages(RxOrder order, List<ProductionStage> stages, User labLeader) {
        for (ProductionStage st : stages) {
            rxOrderStageRepository.save(RxOrderStage.builder()
                    .id(new RxOrderStageId(order.getId(), st.getId()))
                    .rxOrder(order)
                    .stage(st)
                    .setBy(labLeader)
                    .build());
        }
    }

    private int deactivateSupersededJobs(
            List<ProductionJob> allJobs, ProductionJob parentJob, String targetEye, boolean keepParentActive) {
        int maxAttempt = parentJob.getAttemptNo();
        for (ProductionJob pj : allJobs) {
            if (pj.getAttemptNo() > maxAttempt) {
                maxAttempt = pj.getAttemptNo();
            }
            if (!pj.isJobActive()) {
                continue;
            }
            boolean shouldStop = StageExecutionPolicy.EYE_BOTH.equals(targetEye)
                    || (pj.getId().equals(parentJob.getId()) && !keepParentActive);
            if (shouldStop) {
                pj.setJobActive(false);
                pj.setStatus(ProductionJobStatus.STOPPED);
                productionJobRepository.save(pj);
            }
        }
        productionJobRepository.flush();
        return maxAttempt;
    }

    private Blank resolveRemakeBlank(ProductionJob parentJob, Long blankId, String targetEye) {
        if (blankId != null) {
            Blank chosen = blankRepository.findById(blankId).orElse(null);
            if (chosen != null) {
                return chosen;
            }
        }
        List<JobLens> parentLenses = jobLensRepository.findByProductionJobId(parentJob.getId());
        for (JobLens lens : parentLenses) {
            if (StageExecutionPolicy.matchesEye(lens, targetEye) && lens.getBlank() != null) {
                return lens.getBlank();
            }
        }
        if (!parentLenses.isEmpty() && parentLenses.get(0).getBlank() != null) {
            return parentLenses.get(0).getBlank();
        }
        List<Blank> compatible = blankRepository.findCompatibleBlanks(parentJob.getOrderItem().getLensProduct().getId());
        return compatible.isEmpty() ? null : compatible.get(0);
    }

    private List<OrderEye> selectRemakeEyes(Long orderItemId, String targetEye) {
        List<OrderEye> allOrderEyes = orderEyeRepository.findByOrderItemId(orderItemId);
        if (StageExecutionPolicy.EYE_BOTH.equals(targetEye)) {
            return allOrderEyes;
        }
        List<OrderEye> selected = new ArrayList<>();
        for (OrderEye eye : allOrderEyes) {
            if (eye.getSide() != null && targetEye.equalsIgnoreCase(eye.getSide().name())) {
                selected.add(eye);
            }
        }
        return selected.isEmpty() ? allOrderEyes : selected;
    }

    private List<ProductionStage> resolveRemakeStages(ProductionJob parentJob, List<Long> stageIds) {
        List<ProductionStage> route = new ArrayList<>();
        if (stageIds != null && !stageIds.isEmpty()) {
            for (Long sId : stageIds) {
                productionStageRepository.findById(sId).ifPresent(route::add);
            }
            return route;
        }
        for (RxOrderStage os : rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(
                parentJob.getOrderItem().getRxOrder().getId())) {
            route.add(os.getStage());
        }
        if (!route.isEmpty()) {
            return route;
        }
        Set<ProductionStage> unique = new LinkedHashSet<>();
        for (StageExecution exec : stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(parentJob.getId())) {
            if (exec.getStage() != null) {
                unique.add(exec.getStage());
            }
        }
        return new ArrayList<>(unique);
    }
}
