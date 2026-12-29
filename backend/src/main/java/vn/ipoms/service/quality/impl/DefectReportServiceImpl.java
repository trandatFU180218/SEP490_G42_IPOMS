package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.validator.DefectReportValidator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefectReportServiceImpl implements DefectReportService {

    private static final List<DispositionDecision> NO_DECISION_FILTER = List.of(DispositionDecision.REWORK);

    private final DefectReportRepository defectReportRepository;
    private final LabDispositionRepository labDispositionRepository;
    private final ProductionJobRepository productionJobRepository;
    private final JobLensRepository jobLensRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;
    private final DefectCodeRepository defectCodeRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final QcInspectionRepository qcInspectionRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public DefectReportResponse reportDefect(Long jobId, ReportDefectRequest request, List<MultipartFile> photos, Long currentUserId) {
        // 1. Validate input & load core records
        ReportDefectRequest req = request != null ? request : new ReportDefectRequest();
        List<MultipartFile> files = DefectReportValidator.requireValidPhotos(photos);
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Production job not found: " + jobId));
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(jobId);
        DefectReportValidator.requireReportableJob(job, defectReportRepository.existsOpenByProductionJobId(jobId), lenses);

        String eyeVal = StageExecutionPolicy.normalizeEye(req.getEye(), StageExecutionPolicy.EYE_BOTH);
        List<JobLens> affectedLenses = getAffectedLenses(lenses, eyeVal);
        JobLens primaryLens = affectedLenses.isEmpty() ? lenses.get(0) : affectedLenses.get(0);

        Long defectCodeId = req.getDefectCodeId() != null ? req.getDefectCodeId() : 1L;
        Long originStageId = req.getOriginStageId() != null ? req.getOriginStageId() : 2L;
        String description = req.getDescription() != null ? req.getDescription() : "Defect reported";

        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect code not found: " + defectCodeId));
        ProductionStage responsibleStage = productionStageRepository.findById(originStageId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Production stage not found: " + originStageId));
        Employee reporter = employeeRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
        Employee responsibleWorker = req.getResponsibleEmployeeId() != null
                ? employeeRepository.findById(req.getResponsibleEmployeeId()).orElse(null) : null;

        List<StageExecution> allRuns = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
        List<StageExecution> currentRuns = StageExecutionPolicy.currentRows(allRuns, eyeVal);
        StageExecution current = findActiveOrNextExecution(currentRuns);
        boolean arCoated = isArCoatFinished(currentRuns);

        String qcRecommendation = DefectReportValidator.requireRecommendation(req.getQcRecommendation(), arCoated);
        boolean isQc = isQcReport(reporter, primaryLens, current);

        int stageNo = responsibleStage.getStageNo() != null ? responsibleStage.getStageNo() : 2;
        QcJobPassRequest inspectionReq = req.getInspection();
        QcCheckpoint checkpoint = resolveCheckpoint(inspectionReq, lenses, stageNo);

        DefectReportValidator.requireQcPrerequisites(
                isQc, responsibleWorker, checkpoint, affectedLenses.isEmpty() ? lenses : affectedLenses, allRuns);

        // 2. Execute: record QC inspections, lock lenses, save report & photos, stop running stage
        boolean isFail2 = checkpoint == QcCheckpoint.QC2;
        LensStatus failStatus = isFail2 ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
        LensStatus passStatus = isFail2 ? LensStatus.PASS_2 : LensStatus.PASS_1;

        QcInspection savedInspection = isQc
                ? recordQcInspections(inspectionReq, lenses, affectedLenses, primaryLens, checkpoint, passStatus, failStatus, description, reporter)
                : null;

        for (JobLens lens : affectedLenses) {
            if (lens.getLensStatus() != failStatus) {
                lens.setLensStatus(failStatus);
                jobLensRepository.save(lens);
            }
        }

        DefectReport savedReport = defectReportRepository.save(DefectReport.builder()
                .productionJob(job)
                .qcInspection(savedInspection)
                .source(isQc ? DefectSource.QC : DefectSource.WORKER)
                .eye(eyeVal)
                .qcRecommendation(qcRecommendation)
                .defectCode(defectCode)
                .description(description)
                .responsibleStage(responsibleStage)
                .responsibleWorker(responsibleWorker)
                .reportedBy(reporter)
                .build());

        if (!files.isEmpty()) {
            savePhotos(savedReport, currentUserId, files);
        }

        stopJobAndInProcessStage(job, current, reporter, description, eyeVal, lenses.size());

        return DefectReportResponse.from(savedReport);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DefectReportDetailResponse> getDefectReports(
            List<String> statusCodes, String decision, String keyword, Long jobId, Pageable pageable) {

        Pageable clamped = ProductionPageHelper.clamp(pageable);

        Set<String> statusSet = ProductionPageHelper.normalizeUpperTokens(statusCodes);
        boolean wantsDecided = statusSet.contains("DECIDED");
        boolean wantsAwaiting = statusSet.contains("AWAITING_LAB_DECISION");
        if (!statusSet.isEmpty() && !wantsDecided && !wantsAwaiting) {
            return Page.empty(clamped);
        }
        boolean decidedOnly = wantsDecided && !wantsAwaiting;
        boolean awaitingOnly = wantsAwaiting && !wantsDecided;

        List<DispositionDecision> decisionFilter = DefectReportValidator.resolveDecisionFilter(decision);
        if (decisionFilter != null && decisionFilter.isEmpty()) {
            return Page.empty(clamped);
        }
        boolean filterDecisions = decisionFilter != null;
        List<DispositionDecision> decisionsParam = filterDecisions ? decisionFilter : NO_DECISION_FILTER;

        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);

        Page<DefectReport> page = defectReportRepository.searchDefectReports(
                jobId, decidedOnly, awaitingOnly, filterDecisions, decisionsParam, keywordPattern,
                ProductionPageHelper.unsorted(clamped));

        List<DefectReportDetailResponse> content = batchMapDetailResponses(page.getContent());
        return new PageImpl<>(content, clamped, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public DefectReportDetailResponse getDefectReportDetail(Long id) {
        DefectReport report = defectReportRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect report not found: " + id));
        LabDisposition disposition = labDispositionRepository.findByDefectReportId(report.getId()).orElse(null);
        ProductionJob job = report.getProductionJob();
        List<JobLens> lenses = job != null ? jobLensRepository.findByProductionJobId(job.getId()) : List.of();
        List<StageExecution> execs = job != null
                ? stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()) : List.of();
        List<Attachment> photos = attachmentRepository.findByDefectReportId(report.getId());

        Map<Long, List<QcInspection>> inspectionsByLens = new HashMap<>();
        if (report.getQcInspection() != null) {
            for (JobLens lens : lenses) {
                inspectionsByLens.put(lens.getId(), qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(lens.getId()));
            }
        }
        return buildDetailResponse(report, disposition, lenses, execs, photos, inspectionsByLens, null);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPhotoFile getPhoto(Long reportId, Long photoId) {
        Attachment photo = attachmentRepository.findByIdAndDefectReportId(photoId, reportId)
                .orElseThrow(ResourceNotFoundException::new);
        if (photo.getMimeType() == null || !DefectReportValidator.PHOTO_TYPES.contains(photo.getMimeType())) {
            throw new ResourceNotFoundException();
        }
        return new OrderPhotoFile(fileStorageService.load(photo.getFileUrl()), photo.getFileName(), photo.getMimeType());
    }

    /** Batch-maps one page of defect reports using fixed batch queries instead of N+1 per report. */
    private List<DefectReportDetailResponse> batchMapDetailResponses(List<DefectReport> reports) {
        if (reports.isEmpty()) {
            return List.of();
        }
        List<Long> reportIds = new ArrayList<>(reports.size());
        Set<Long> jobIds = new LinkedHashSet<>();
        for (DefectReport report : reports) {
            reportIds.add(report.getId());
            if (report.getProductionJob() != null) {
                jobIds.add(report.getProductionJob().getId());
            }
        }

        Map<Long, LabDisposition> dispositionByReport = new HashMap<>();
        for (LabDisposition disp : labDispositionRepository.findByDefectReportIdIn(reportIds)) {
            dispositionByReport.put(disp.getDefectReport().getId(), disp);
        }

        Map<Long, List<JobLens>> lensesByJob = new HashMap<>();
        List<Long> allLensIds = new ArrayList<>();
        if (!jobIds.isEmpty()) {
            for (JobLens lens : jobLensRepository.findByProductionJobIdIn(jobIds)) {
                lensesByJob.computeIfAbsent(lens.getProductionJob().getId(), k -> new ArrayList<>()).add(lens);
                allLensIds.add(lens.getId());
            }
        }

        Map<Long, List<StageExecution>> execsByJob = new HashMap<>();
        if (!jobIds.isEmpty()) {
            for (StageExecution exec : stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(jobIds)) {
                execsByJob.computeIfAbsent(exec.getProductionJob().getId(), k -> new ArrayList<>()).add(exec);
            }
        }

        Map<Long, List<Attachment>> photosByReport = new HashMap<>();
        for (Attachment photo : defectReportRepository.findPhotosByDefectReportIdIn(reportIds)) {
            if (photo.getDefectReport() != null) {
                photosByReport.computeIfAbsent(photo.getDefectReport().getId(), k -> new ArrayList<>()).add(photo);
            }
        }

        Map<Long, List<QcInspection>> inspectionsByLens = new HashMap<>();
        if (!allLensIds.isEmpty()) {
            for (QcInspection qi : qcInspectionRepository.findByJobLensIdInOrderByInspectedAtDesc(allLensIds)) {
                if (qi.getJobLens() != null) {
                    inspectionsByLens.computeIfAbsent(qi.getJobLens().getId(), k -> new ArrayList<>()).add(qi);
                }
            }
        }

        List<ProductionStage> fallbackStages = null;
        List<DefectReportDetailResponse> responses = new ArrayList<>(reports.size());
        for (DefectReport report : reports) {
            ProductionJob job = report.getProductionJob();
            Long jobId = job != null ? job.getId() : null;
            List<JobLens> lenses = jobId != null ? lensesByJob.getOrDefault(jobId, List.of()) : List.of();
            List<StageExecution> execs = jobId != null ? execsByJob.getOrDefault(jobId, List.of()) : List.of();
            if (execs.isEmpty() && fallbackStages == null) {
                fallbackStages = productionStageRepository.findAllByOrderByStageNoAsc();
            }
            responses.add(buildDetailResponse(
                    report,
                    dispositionByReport.get(report.getId()),
                    lenses,
                    execs,
                    photosByReport.getOrDefault(report.getId(), List.of()),
                    inspectionsByLens,
                    fallbackStages));
        }
        return responses;
    }

    private DefectReportDetailResponse buildDetailResponse(
            DefectReport report,
            LabDisposition disp,
            List<JobLens> lenses,
            List<StageExecution> rawExecs,
            List<Attachment> photoEntities,
            Map<Long, List<QcInspection>> inspectionsByLens,
            List<ProductionStage> cachedFallbackStages) {

        String status = disp != null ? "DECIDED" : "AWAITING_LAB_DECISION";
        ProductionJob job = report.getProductionJob();
        String eye = report.getEye() != null ? report.getEye() : StageExecutionPolicy.EYE_BOTH;

        DefectReportDetailResponse.NamedItem defectCode = report.getDefectCode() != null
                ? DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getDefectCode().getId())
                        .code(report.getDefectCode().getCode())
                        .name(report.getDefectCode().getName())
                        .build()
                : null;

        DefectReportDetailResponse.NamedItem originStage = report.getResponsibleStage() != null
                ? toStageNamedItem(report.getResponsibleStage())
                : null;

        DefectReportDetailResponse.NamedItem responsible = null;
        if (report.getResponsibleWorker() != null) {
            Employee rw = report.getResponsibleWorker();
            responsible = DefectReportDetailResponse.NamedItem.builder()
                    .id(rw.getId())
                    .code(rw.getEmployeeCode() != null ? rw.getEmployeeCode() : "EMP" + rw.getId())
                    .employeeId(rw.getId())
                    .name(rw.getFullName())
                    .build();
        }

        DefectReportDetailResponse.DecisionInfo decisionInfo = null;
        if (disp != null) {
            decisionInfo = DefectReportDetailResponse.DecisionInfo.builder()
                    .decision(disp.getDecision() != null ? disp.getDecision().name() : null)
                    .eye(disp.getEye())
                    .reworkStage(disp.getReturnStage() != null ? toStageNamedItem(disp.getReturnStage()) : null)
                    .newJobNumber(disp.getRemakeJob() != null ? disp.getRemakeJob().getJobNo() : null)
                    .reason(disp.getReason())
                    .decidedBy(disp.getDecidedBy() != null ? disp.getDecidedBy().getUsername() : "Lab Leader")
                    .decidedAt(disp.getDecidedAt())
                    .build();
        }

        OrderItem orderItem = job != null ? job.getOrderItem() : null;
        RxOrder order = orderItem != null ? orderItem.getRxOrder() : null;
        var product = orderItem != null ? orderItem.getLensProduct() : null;
        var coating = product != null ? product.getCoating() : null;

        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (orderItem != null && orderItem.getEyes() != null) {
            for (OrderEye eyeItem : orderItem.getEyes()) {
                prescription.add(JobPrescriptionEyeResponse.builder()
                        .eye(eyeItem.getSide() != null ? eyeItem.getSide().name() : "L")
                        .sph(eyeItem.getSph() != null ? eyeItem.getSph().doubleValue() : 0.0)
                        .cyl(eyeItem.getCyl() != null ? eyeItem.getCyl().doubleValue() : 0.0)
                        .axis(eyeItem.getAxis() != null ? eyeItem.getAxis().doubleValue() : null)
                        .add(eyeItem.getAddPower() != null ? eyeItem.getAddPower().doubleValue() : null)
                        .quantity(1)
                        .build());
            }
        }

        List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(rawExecs);
        Set<Long> routeStageIdSet = new LinkedHashSet<>();
        boolean arCoated = false;
        for (StageExecution exec : latestExecs) {
            if (exec.getStage() != null) {
                routeStageIdSet.add(exec.getStage().getId());
                if (Integer.valueOf(4).equals(exec.getStage().getStageNo())
                        && exec.getStatus() == StageExecutionStatus.FINISHED) {
                    arCoated = true;
                }
            }
        }

        JobStageResponse currentJobStage = buildCurrentStageResponse(latestExecs);
        List<Long> routeStageIds = new ArrayList<>(routeStageIdSet);
        if (routeStageIds.isEmpty()) {
            List<ProductionStage> allStages = cachedFallbackStages != null
                    ? cachedFallbackStages : productionStageRepository.findAllByOrderByStageNoAsc();
            for (ProductionStage stage : allStages) {
                routeStageIds.add(stage.getId());
            }
        }

        String blankCode = null;
        for (JobLens lens : lenses) {
            if (lens.getBlank() != null) {
                blankCode = lens.getBlank().getBlankCode();
                break;
            }
        }

        List<DefectReportDetailResponse.PhotoInfo> photos = new ArrayList<>(photoEntities.size());
        for (Attachment photo : photoEntities) {
            photos.add(new DefectReportDetailResponse.PhotoInfo(photo.getId(), photo.getFileName()));
        }

        QcInspection reportQi = report.getQcInspection();
        String checkpoint = reportQi != null && reportQi.getCheckpoint() != null ? reportQi.getCheckpoint().name() : null;
        String confirmedByName = reportQi != null
                ? (reportQi.getInspectedBy() != null ? reportQi.getInspectedBy().getFullName() : "QC Inspector")
                : null;
        LocalDateTime confirmedAt = reportQi != null ? reportQi.getInspectedAt() : null;

        int originStageNo = (report.getResponsibleStage() != null && report.getResponsibleStage().getStageNo() != null)
                ? report.getResponsibleStage().getStageNo() : 2;
        String failLevel = (reportQi != null && reportQi.getCheckpoint() != null)
                ? (reportQi.getCheckpoint() == QcCheckpoint.QC2 ? "FAIL_2" : "FAIL_1")
                : (originStageNo > 2 ? "FAIL_2" : "FAIL_1");

        String qcRec = (report.getQcRecommendation() != null && !report.getQcRecommendation().isBlank())
                ? report.getQcRecommendation() : "REWORK";

        return DefectReportDetailResponse.builder()
                .id(report.getId())
                .status(status)
                .source(report.getSource() != null ? report.getSource().name() : "QC")
                .checkpoint(checkpoint)
                .failLevel(failLevel)
                .qcRecommendation(qcRec)
                .orderId(order != null ? order.getId() : null)
                .orderCode(order != null ? order.getOrderCode() : null)
                .priority(order != null && order.isUrgent() ? "URGENT" : "NORMAL")
                .itemId(orderItem != null ? orderItem.getId() : null)
                .lensId(product != null ? product.getId() : null)
                .lensName(product != null ? product.getNameDaisy() : "Standard Lens")
                .coatingName(coating != null ? coating.getName() : null)
                .skipArCoat(coating != null && !coating.isHasArCoat())
                .jobId(job != null ? job.getId() : null)
                .jobNumber(job != null ? job.getJobNo() : null)
                .jobStage(currentJobStage)
                .routeStageIds(routeStageIds)
                .eye(eye)
                .defectCode(defectCode)
                .originStage(originStage)
                .responsible(responsible)
                .description(report.getDescription())
                .photoCount(photos.size())
                .photos(photos)
                .reportedBy(report.getReportedBy() != null ? report.getReportedBy().getFullName() : "Worker")
                .reportedAt(report.getReportedAt())
                .confirmedBy(confirmedByName)
                .confirmedAt(confirmedAt)
                .decision(decisionInfo)
                .blankCode(blankCode)
                .reworkCount(job != null && job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .arCoated(arCoated)
                .prescription(prescription)
                .inspections(buildInspectionInfos(report, lenses, inspectionsByLens))
                .build();
    }

    private DefectReportDetailResponse.NamedItem toStageNamedItem(ProductionStage stage) {
        return DefectReportDetailResponse.NamedItem.builder()
                .id(stage.getId())
                .code(stage.getStageCode())
                .name(stage.getName())
                .stageCode(stage.getStageCode())
                .stageName(stage.getName())
                .build();
    }

    private JobStageResponse buildCurrentStageResponse(List<StageExecution> latestExecs) {
        StageExecution currentExec = null;
        for (StageExecution exec : latestExecs) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS || exec.getStatus() == StageExecutionStatus.STOPPED) {
                currentExec = exec;
                break;
            }
        }
        if (currentExec == null) {
            for (StageExecution exec : latestExecs) {
                if (exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                    currentExec = exec;
                    break;
                }
            }
        }
        if (currentExec != null && currentExec.getStage() != null) {
            return JobStageResponse.builder()
                    .id(currentExec.getStage().getId())
                    .stageCode(currentExec.getStage().getStageCode())
                    .stageName(currentExec.getStage().getName())
                    .seqNo(currentExec.getSeq())
                    .stageNo(currentExec.getStage().getStageNo())
                    .build();
        }
        return JobStageResponse.builder()
                .id(2L).stageCode("SURFACE").stageName("Surface").seqNo(2).stageNo(2).build();
    }

    private QcInspection recordQcInspections(
            QcJobPassRequest inspectionReq,
            List<JobLens> lenses,
            List<JobLens> affectedLenses,
            JobLens primaryLens,
            QcCheckpoint cp,
            LensStatus passStatus,
            LensStatus failStatus,
            String description,
            Employee reporter) {

        Set<Long> affectedIds = new LinkedHashSet<>();
        for (JobLens al : affectedLenses) {
            affectedIds.add(al.getId());
        }

        Map<String, QcJobPassRequest.QcEyeReadingRequest> readingsByEye = indexEyeReadings(inspectionReq);
        QcInspection savedInspection = null;
        for (JobLens lens : lenses) {
            String side = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                    ? lens.getOrderEye().getSide().name().toUpperCase() : "";
            QcJobPassRequest.QcEyeReadingRequest eyeData = readingsByEye.get(side);
            if (eyeData == null) {
                continue;
            }
            boolean isAffected = affectedIds.contains(lens.getId());
            boolean isPass = "PASS".equalsIgnoreCase(eyeData.getResult()) && !isAffected;
            QcResult eyeResult = isPass ? QcResult.PASS : QcResult.FAIL;

            String eyeRemarks = (eyeData.getRemarks() != null && !eyeData.getRemarks().isBlank())
                    ? eyeData.getRemarks()
                    : (eyeResult == QcResult.FAIL ? description : null);

            QcInspection saved = qcInspectionRepository.save(QcInspection.builder()
                    .jobLens(lens)
                    .checkpoint(cp)
                    .result(eyeResult)
                    .measuredSph(eyeData.getMeasuredSph())
                    .measuredCyl(eyeData.getMeasuredCyl())
                    .measuredAxis(eyeData.getMeasuredAxis())
                    .remarks(eyeRemarks)
                    .inspectedBy(reporter)
                    .build());

            lens.setLensStatus(eyeResult == QcResult.PASS ? passStatus : failStatus);
            jobLensRepository.save(lens);

            if (eyeResult == QcResult.FAIL && (savedInspection == null || lens.getId().equals(primaryLens.getId()))) {
                savedInspection = saved;
            }
        }

        if (savedInspection == null) {
            savedInspection = qcInspectionRepository.save(QcInspection.builder()
                    .jobLens(primaryLens)
                    .checkpoint(cp)
                    .result(QcResult.FAIL)
                    .measuredSph(BigDecimal.ZERO)
                    .measuredCyl(BigDecimal.ZERO)
                    .measuredAxis(0)
                    .remarks(description)
                    .inspectedBy(reporter)
                    .build());
        }
        return savedInspection;
    }

    private void stopJobAndInProcessStage(
            ProductionJob job,
            StageExecution current,
            Employee reporter,
            String description,
            String eyeVal,
            int totalLensCount) {
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        if (current != null && current.getStatus() == StageExecutionStatus.IN_PROCESS) {
            if (current.getWorker() == null) {
                current.setWorker(reporter);
            }
            if (current.getStartedAt() == null) {
                current.setStartedAt(LocalDateTime.now());
            }
            current.setCompletedAt(LocalDateTime.now());
            current.setStatus(StageExecutionStatus.STOPPED);
            current.setStopReason(description);
            current.setNgQty(StageExecutionPolicy.EYE_BOTH.equals(eyeVal) ? Math.min(2, totalLensCount) : 1);
            stageExecutionRepository.save(current);
        }
    }

    private StageExecution findActiveOrNextExecution(List<StageExecution> executions) {
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                return exec;
            }
        }
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                return exec;
            }
        }
        return null;
    }

    private boolean isArCoatFinished(List<StageExecution> executions) {
        for (StageExecution exec : executions) {
            if (exec.getStage() != null && Integer.valueOf(4).equals(exec.getStage().getStageNo())
                    && exec.getStatus() == StageExecutionStatus.FINISHED) {
                return true;
            }
        }
        return false;
    }

    private boolean isQcReport(Employee reporter, JobLens primaryLens, StageExecution current) {
        if ("QC".equalsIgnoreCase(reporter.getDepartment()) || "QUALITY".equalsIgnoreCase(reporter.getDepartment())) {
            return true;
        }
        if (primaryLens.getLensStatus() == LensStatus.WAITING_QC1 || primaryLens.getLensStatus() == LensStatus.WAITING_QC2) {
            return true;
        }
        return current != null && current.getStage() != null
                && ("QC1".equalsIgnoreCase(current.getStage().getName())
                        || "QC2".equalsIgnoreCase(current.getStage().getName()));
    }

    /** Stores the file content like the delivery proofs; the files are removed again when the transaction rolls back. */
    private void savePhotos(DefectReport report, Long uploaderId, List<MultipartFile> files) {
        User uploader = userRepository.findById(uploaderId).orElseThrow(ResourceNotFoundException::new);
        List<String> storedPaths = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                for (String path : storedPaths) {
                    try {
                        fileStorageService.delete(path);
                    } catch (AppException exception) {
                        log.warn("Could not remove rolled-back defect photo: {}", path, exception);
                    }
                }
            }
        });

        for (MultipartFile file : files) {
            String path = fileStorageService.store(file, "defects/" + report.getId());
            storedPaths.add(path);
            String name = StringUtils.getFilename(file.getOriginalFilename());
            if (!StringUtils.hasText(name) || name.length() > 255) {
                name = "defect-photo";
            }
            attachmentRepository.save(Attachment.builder()
                    .defectReport(report)
                    .uploadedBy(uploader)
                    .fileUrl(path)
                    .fileName(name)
                    .mimeType(file.getContentType())
                    .fileSize((int) file.getSize())
                    .build());
        }
    }

    private List<JobLens> getAffectedLenses(List<JobLens> lenses, String eye) {
        if (lenses.isEmpty() || StageExecutionPolicy.EYE_BOTH.equals(eye)) {
            return lenses;
        }
        List<JobLens> filtered = new ArrayList<>();
        for (JobLens lens : lenses) {
            if (StageExecutionPolicy.matchesEye(lens, eye)) {
                filtered.add(lens);
            }
        }
        return filtered.isEmpty() ? lenses : filtered;
    }

    private List<DefectReportDetailResponse.InspectionInfo> buildInspectionInfos(
            DefectReport report, List<JobLens> lenses, Map<Long, List<QcInspection>> inspectionsByLens) {
        if (report.getQcInspection() == null) {
            return Collections.emptyList();
        }
        QcCheckpoint gateCp = report.getQcInspection().getCheckpoint();
        List<JobLens> sortedLenses = new ArrayList<>(lenses);
        sortedLenses.sort(Comparator.comparingInt(l -> (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                ? l.getOrderEye().getSide().ordinal() : 0));

        List<DefectReportDetailResponse.InspectionInfo> result = new ArrayList<>();
        for (JobLens lens : sortedLenses) {
            List<QcInspection> history = inspectionsByLens.getOrDefault(lens.getId(), List.of());
            for (QcInspection qi : history) {
                if (gateCp == null || qi.getCheckpoint() == gateCp) {
                    result.add(toInspectionInfo(qi, lens));
                    break;
                }
            }
        }
        if (result.isEmpty()) {
            QcInspection qi = report.getQcInspection();
            result.add(toInspectionInfo(qi, qi.getJobLens()));
        }
        return result;
    }

    private DefectReportDetailResponse.InspectionInfo toInspectionInfo(QcInspection qi, JobLens lens) {
        String side = (lens != null && lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
        return DefectReportDetailResponse.InspectionInfo.builder()
                .eye(side)
                .checkpoint(qi.getCheckpoint() != null ? qi.getCheckpoint().name() : null)
                .result(qi.getResult() != null ? qi.getResult().name() : null)
                .measuredSph(qi.getMeasuredSph())
                .measuredCyl(qi.getMeasuredCyl())
                .measuredAxis(qi.getMeasuredAxis())
                .remarks(qi.getRemarks())
                .inspectedBy(qi.getInspectedBy() != null ? qi.getInspectedBy().getFullName() : null)
                .inspectedAt(qi.getInspectedAt())
                .build();
    }

    private QcCheckpoint resolveCheckpoint(QcJobPassRequest inspectionReq, List<JobLens> lenses, int stageNo) {
        if (inspectionReq != null && inspectionReq.getCheckpoint() != null) {
            String cpStr = inspectionReq.getCheckpoint().trim().toUpperCase();
            if ("QC2".equals(cpStr)) return QcCheckpoint.QC2;
            if ("QC1".equals(cpStr)) return QcCheckpoint.QC1;
        }
        for (JobLens lens : lenses) {
            if (lens.getLensStatus() == LensStatus.WAITING_QC2) return QcCheckpoint.QC2;
        }
        for (JobLens lens : lenses) {
            if (lens.getLensStatus() == LensStatus.WAITING_QC1) return QcCheckpoint.QC1;
        }
        return stageNo > 2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;
    }

    private Map<String, QcJobPassRequest.QcEyeReadingRequest> indexEyeReadings(QcJobPassRequest inspectionReq) {
        Map<String, QcJobPassRequest.QcEyeReadingRequest> byEye = new HashMap<>();
        if (inspectionReq == null || inspectionReq.getEyes() == null) {
            return byEye;
        }
        for (QcJobPassRequest.QcEyeReadingRequest item : inspectionReq.getEyes()) {
            if (item != null && item.getEye() != null && !item.getEye().isBlank()) {
                byEye.put(item.getEye().trim().toUpperCase(), item);
            }
        }
        return byEye;
    }
}
