package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.service.production.mapper.JobResponseMapper;
import vn.ipoms.service.quality.QcInspectionService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class JobOperationServiceImpl implements JobOperationService {

    private static final List<Long> NO_ID_FILTER = List.of(-1L);

    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final EmployeeRepository employeeRepository;
    private final DefectReportRepository defectReportRepository;
    @SuppressWarnings("unused") // Giữ lại trong constructor để tương thích ngược với các unit test hiện có.
    private final LabDispositionRepository labDispositionRepository;
    private final WorkerStationService workerStationService;
    private final QcInspectionService qcInspectionService;

    @Override
    @Transactional(readOnly = true)
    public Page<JobResponse> getJobs(
            String code,
            String keyword,
            List<Long> ids,
            List<String> statusCodes,
            List<String> displayStatuses,
            Long orderId,
            Pageable pageable) {

        Pageable normalizedPage = ProductionPageHelper.normalize(pageable);
        List<String> statusFilter = ProductionPageHelper.normalizeTokens(
                displayStatuses != null && !displayStatuses.isEmpty() ? displayStatuses : statusCodes);

        // 1. Quét mã vạch trực tiếp theo số JOB: ưu tiên lần chạy đang mở (active) hơn lịch sử đã dừng.
        if (code != null && !code.isBlank()) {
            List<ProductionJob> matches = productionJobRepository
                    .findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc(code.trim());
            if (matches.isEmpty()) {
                return Page.empty(normalizedPage);
            }
            List<JobResponse> filtered = filterByDisplayStatus(
                    mapToJobResponses(List.of(matches.get(0))), statusFilter);
            return new PageImpl<>(ProductionPageHelper.slice(filtered, normalizedPage), normalizedPage, filtered.size());
        }

        // 2. Quy đổi danh sách ID JOB theo lô (thay thế các lần chạy cũ đã đóng bằng JOB đang mở).
        boolean filterByIds = ids != null && !ids.isEmpty();
        List<Long> resolvedIds = filterByIds ? resolveActiveJobIds(ids) : NO_ID_FILTER;

        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);

        // 3. Không lọc theo trạng thái hiển thị suy diễn: phân trang trực tiếp trên DB rồi tải theo lô cho 1 trang.
        if (statusFilter.isEmpty()) {
            Page<ProductionJob> page = productionJobRepository.searchLatestJobs(
                    orderId, keywordPattern, filterByIds, resolvedIds, ProductionPageHelper.unsorted(normalizedPage));
            return new PageImpl<>(mapToJobResponses(page.getContent()), normalizedPage, page.getTotalElements());
        }

        // 4. Có lọc theo trạng thái hiển thị suy diễn: dùng chung JPQL với Pageable.unpaged(), sau đó lọc & cắt trang.
        List<ProductionJob> candidates = productionJobRepository.searchLatestJobs(
                orderId, keywordPattern, filterByIds, resolvedIds, Pageable.unpaged()).getContent();
        List<JobResponse> filtered = filterByDisplayStatus(mapToJobResponses(candidates), statusFilter);
        return new PageImpl<>(ProductionPageHelper.slice(filtered, normalizedPage), normalizedPage, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public JobDetailResponse getJobDetail(Long id) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean hasOpenDefect = defectReportRepository.existsOpenByProductionJobId(job.getId());
        return JobResponseMapper.toJobDetailResponse(job, executions, jobLenses, hasOpenDefect);
    }

    @Override
    @Transactional
    public JobResponse startJob(Long id, Long userId) {
        requireEmployeeOf(userId);
        workerStationService.startJob(id, userId);
        return loadAndMapSingleJob(id);
    }

    @Override
    @Transactional
    public JobResponse completeJob(Long id, Long userId) {
        requireEmployeeOf(userId);
        workerStationService.completeJob(id, userId);
        return loadAndMapSingleJob(id);
    }

    @Override
    @Transactional
    public JobResponse qcPass(Long id, Long userId, QcJobPassRequest request) {
        Employee inspector = requireEmployeeOf(userId);
        ProductionJob updated = qcInspectionService.passJobQc(id, inspector.getId(), request);
        return mapSingleJobResponse(updated);
    }

    @Override
    @Transactional
    public List<JobResponse> batchStart(BatchStartRequest request, Long userId) {
        if (request == null || request.getJobIds() == null) {
            return List.of();
        }
        return request.getJobIds().stream()
                .map(id -> startJob(id, userId))
                .toList();
    }

    @Override
    @Transactional
    public List<JobResponse> batchComplete(BatchCompleteRequest request, Long userId) {
        if (request == null) {
            return List.of();
        }
        if (request.getJobIds() != null && !request.getJobIds().isEmpty()) {
            return request.getJobIds().stream()
                    .map(jobId -> completeJob(jobId, userId))
                    .toList();
        }
        if (request.getItems() == null) {
            return List.of();
        }
        return request.getItems().stream()
                .filter(item -> item.getJobId() != null)
                .map(item -> completeJob(item.getJobId(), userId))
                .toList();
    }

    private JobResponse loadAndMapSingleJob(Long id) {
        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapSingleJobResponse(updated);
    }

    private Employee requireEmployeeOf(Long userId) {
        return employeeRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
    }

    private List<Long> resolveActiveJobIds(List<Long> requested) {
        Map<Long, ProductionJob> jobsById = new HashMap<>();
        Set<Long> inactiveOrderItemIds = new LinkedHashSet<>();
        for (ProductionJob pj : productionJobRepository.findAllById(requested)) {
            jobsById.put(pj.getId(), pj);
            if (!pj.isJobActive() && pj.getOrderItem() != null) {
                inactiveOrderItemIds.add(pj.getOrderItem().getId());
            }
        }

        Map<Long, Long> activeJobByItem = new HashMap<>();
        if (!inactiveOrderItemIds.isEmpty()) {
            for (ProductionJob active : productionJobRepository.findByOrderItemIdInAndJobActiveTrue(inactiveOrderItemIds)) {
                activeJobByItem.putIfAbsent(active.getOrderItem().getId(), active.getId());
            }
        }

        List<Long> resolved = new ArrayList<>(requested.size());
        for (Long id : requested) {
            ProductionJob pj = jobsById.get(id);
            if (pj != null && !pj.isJobActive() && pj.getOrderItem() != null) {
                resolved.add(activeJobByItem.getOrDefault(pj.getOrderItem().getId(), id));
            } else {
                resolved.add(id);
            }
        }
        return resolved;
    }

    private List<JobResponse> filterByDisplayStatus(List<JobResponse> responses, List<String> statusFilter) {
        return statusFilter.isEmpty()
                ? responses
                : responses.stream().filter(resp -> statusFilter.contains(resp.getStatus())).toList();
    }

    private List<JobResponse> mapToJobResponses(List<ProductionJob> jobs) {
        if (jobs.isEmpty()) {
            return List.of();
        }
        List<Long> jobIds = jobs.stream().map(ProductionJob::getId).toList();

        Map<Long, List<StageExecution>> execsByJob = new HashMap<>();
        for (StageExecution exec : stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(jobIds)) {
            execsByJob.computeIfAbsent(exec.getProductionJob().getId(), k -> new ArrayList<>()).add(exec);
        }

        Map<Long, List<JobLens>> lensesByJob = new HashMap<>();
        for (JobLens lens : jobLensRepository.findByProductionJobIdIn(jobIds)) {
            lensesByJob.computeIfAbsent(lens.getProductionJob().getId(), k -> new ArrayList<>()).add(lens);
        }

        Set<Long> jobsWithOpenDefect = new HashSet<>(defectReportRepository.findJobIdsWithOpenDefect(jobIds));

        return jobs.stream()
                .map(job -> JobResponseMapper.toJobResponse(
                        job,
                        StageExecutionPolicy.latestBySeq(execsByJob.getOrDefault(job.getId(), List.of())),
                        lensesByJob.getOrDefault(job.getId(), List.of()),
                        jobsWithOpenDefect.contains(job.getId())))
                .toList();
    }

    private JobResponse mapSingleJobResponse(ProductionJob job) {
        List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean hasOpenDefect = defectReportRepository.existsOpenByProductionJobId(job.getId());
        return JobResponseMapper.toJobResponse(job, latestExecs, jobLenses, hasOpenDefect);
    }
}
