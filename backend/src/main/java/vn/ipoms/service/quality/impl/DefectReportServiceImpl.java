package vn.ipoms.service.quality.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.LocalDateTime;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.*;
import vn.ipoms.entity.order.OrderEye;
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
import vn.ipoms.service.production.QcGatePolicy;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.quality.DefectReportService;

import java.math.BigDecimal;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefectReportServiceImpl implements DefectReportService {

    /** Same limits as the report form (QcReportForm). */
    private static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;
    private static final int MAX_PHOTO_COUNT = 5;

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
    public DefectReportResponse reportDefect(Long jobId, Map<String, Object> body, List<MultipartFile> photos, Long currentUserId) {
        List<MultipartFile> files = requireValidPhotos(photos);
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Production job not found: " + jobId));

        // A closed JOB (Cancelled, replaced by a Remake) takes no new report: it would reopen a cancelled lens.
        if (!job.isJobActive()) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
        boolean hasOpen = defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(jobId).stream()
                .anyMatch(dr -> labDispositionRepository.findByDefectReportId(dr.getId()).isEmpty());
        if (hasOpen) {
            throw new AppException(ErrorCode.DEFECT_ALREADY_OPEN);
        }

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(jobId);
        if (lenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "No job lenses found for job " + jobId);
        }

        // 1. Determine eye scope: 'R', 'L', or 'BOTH'
        String eyeVal = body.get("eye") != null ? body.get("eye").toString().trim().toUpperCase() : "BOTH";
        if (!"R".equalsIgnoreCase(eyeVal) && !"L".equalsIgnoreCase(eyeVal) && !"BOTH".equalsIgnoreCase(eyeVal)) {
            eyeVal = "BOTH";
        }

        // 2. Identify affected lenses based on eye scope
        List<JobLens> affectedLenses = getAffectedLenses(lenses, eyeVal);
        JobLens primaryLens = affectedLenses.isEmpty() ? lenses.get(0) : affectedLenses.get(0);

        // 3. Parse defect details
        Long defectCodeId = body.get("defectCodeId") != null ? Long.valueOf(body.get("defectCodeId").toString()) : 1L;
        Long originStageId = body.get("originStageId") != null ? Long.valueOf(body.get("originStageId").toString()) : 2L;
        String description = body.get("description") != null ? body.get("description").toString() : "Defect reported";

        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect code not found: " + defectCodeId));
        ProductionStage responsibleStage = productionStageRepository.findById(originStageId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Production stage not found: " + originStageId));

        // The reporter is the employee linked to the signed-in account; an account without one may not report.
        Employee reporter = employeeRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));

        Employee responsibleWorker = null;
        Long responsibleWorkerId = null;
        if (body.get("responsibleEmployeeId") != null) {
            try {
                responsibleWorkerId = Long.valueOf(body.get("responsibleEmployeeId").toString());
            } catch (Exception ignored) {}
        } else if (body.get("responsibleWorkerId") != null) {
            try {
                responsibleWorkerId = Long.valueOf(body.get("responsibleWorkerId").toString());
            } catch (Exception ignored) {}
        }
        if (responsibleWorkerId != null) {
            responsibleWorker = employeeRepository.findById(responsibleWorkerId).orElse(null);
        }

        // 4. Determine stage, recommendation & inspection type (QC vs Worker)
        // Current runs of the eye reported, so a one-eye Rework of the other eye does not hide this eye's stage.
        List<StageExecution> executions = StageExecutionPolicy.currentRows(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId), eyeVal);
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .orElseGet(() -> executions.stream()
                        .filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED)
                        .findFirst()
                        .orElse(null));

        boolean arCoated = executions.stream()
                .anyMatch(e -> e.getStage() != null && e.getStage().getStageNo() != null
                        && e.getStage().getStageNo() == 4 && e.getStatus() == StageExecutionStatus.FINISHED);

        String rawRec = body.get("qcRecommendation") != null ? body.get("qcRecommendation").toString().trim().toUpperCase() : "";
        String qcRecommendation;
        if (rawRec.isBlank()) {
            qcRecommendation = arCoated ? "REMAKE" : "REWORK";
        } else if ("REWORK".equals(rawRec) || "REMAKE".equals(rawRec)) {
            if ("REWORK".equals(rawRec) && arCoated) {
                throw new AppException(ErrorCode.AR_COATED_ONCE);
            }
            qcRecommendation = rawRec;
        } else {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Đề xuất xử lý chỉ nhận REWORK hoặc REMAKE");
        }

        boolean isQc = false;
        if (reporter != null && ("QC".equalsIgnoreCase(reporter.getDepartment()) || "QUALITY".equalsIgnoreCase(reporter.getDepartment()))) {
            isQc = true;
        } else if (primaryLens.getLensStatus() == LensStatus.WAITING_QC1
                || primaryLens.getLensStatus() == LensStatus.WAITING_QC2
                || (current != null && current.getStage() != null &&
                    ("QC1".equalsIgnoreCase(current.getStage().getName()) || "QC2".equalsIgnoreCase(current.getStage().getName())))) {
            isQc = true;
        }

        if (isQc && responsibleWorker == null) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Báo cáo lỗi từ QC bắt buộc chọn nhân viên chịu trách nhiệm (MSG-QC-04)");
        }

        QcInspection savedInspection = null;

        int stageNo = (responsibleStage != null && responsibleStage.getStageNo() != null)
                ? responsibleStage.getStageNo() : 2;
        Map<String, Object> inspectionMap = body.get("inspection") instanceof Map<?, ?> m
                ? toStringKeyMap(m) : null;
        QcCheckpoint cp = resolveCheckpoint(inspectionMap, lenses, stageNo);
        boolean isFail2 = cp == QcCheckpoint.QC2;
        LensStatus failStatus = isFail2 ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
        LensStatus passStatus = isFail2 ? LensStatus.PASS_2 : LensStatus.PASS_1;

        if (isQc) {
            // QC1 results (this QC defect report records them) need stage 2 finished for each eye checked (UC-QC-01, 10/12).
            if (cp == QcCheckpoint.QC1) {
                List<StageExecution> allRuns = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
                for (JobLens checked : affectedLenses.isEmpty() ? lenses : affectedLenses) {
                    if (!QcGatePolicy.surfaceFinished(allRuns, QcGatePolicy.sideOf(checked))) {
                        throw new AppException(ErrorCode.SURFACE_NOT_FINISHED);
                    }
                }
            }
            Map<String, Map<String, Object>> readingsByEye = extractInspectionEyes(inspectionMap);
            for (JobLens l : lenses) {
                String side = (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                        ? l.getOrderEye().getSide().name().toUpperCase() : "";
                Map<String, Object> eyeData = readingsByEye.get(side);
                if (eyeData == null) continue;

                boolean isAffected = affectedLenses.stream().anyMatch(al -> al.getId().equals(l.getId()));
                String rawRes = eyeData.get("result") != null ? eyeData.get("result").toString().trim().toUpperCase() : null;
                QcResult eyeResult = "PASS".equals(rawRes) && !isAffected ? QcResult.PASS : QcResult.FAIL;

                BigDecimal sph = parseDecimal(eyeData.get("measuredSph"));
                BigDecimal cyl = parseDecimal(eyeData.get("measuredCyl"));
                Integer axis = parseInteger(eyeData.get("measuredAxis"));
                String eyeRemarks = eyeData.get("remarks") != null && !eyeData.get("remarks").toString().isBlank()
                        ? eyeData.get("remarks").toString()
                        : (eyeResult == QcResult.FAIL ? description : null);

                QcInspection saved = qcInspectionRepository.save(QcInspection.builder()
                        .jobLens(l)
                        .checkpoint(cp)
                        .result(eyeResult)
                        .measuredSph(sph)
                        .measuredCyl(cyl)
                        .measuredAxis(axis)
                        .remarks(eyeRemarks)
                        .inspectedBy(reporter)
                        .build());

                l.setLensStatus(eyeResult == QcResult.PASS ? passStatus : failStatus);
                jobLensRepository.save(l);

                if (eyeResult == QcResult.FAIL && (savedInspection == null || l.getId().equals(primaryLens.getId()))) {
                    savedInspection = saved;
                }
            }

            if (savedInspection == null) {
                // Fallback when no per-eye inspection payload is provided
                QcInspection inspection = QcInspection.builder()
                        .jobLens(primaryLens)
                        .checkpoint(cp)
                        .result(QcResult.FAIL)
                        .measuredSph(BigDecimal.ZERO)
                        .measuredCyl(BigDecimal.ZERO)
                        .measuredAxis(0)
                        .remarks(description)
                        .inspectedBy(reporter)
                        .build();
                savedInspection = qcInspectionRepository.save(inspection);
            }
        }

        // Lock affected lenses directly to FAIL_1/FAIL_2 for Lab Leader disposition
        for (JobLens l : affectedLenses) {
            if (l.getLensStatus() != failStatus) {
                l.setLensStatus(failStatus);
                jobLensRepository.save(l);
            }
        }

        // 5. Create DefectReport linked to ProductionJob and eye (goes straight to Lab Leader)
        DefectReport report = DefectReport.builder()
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
                .build();

        DefectReport savedReport = defectReportRepository.save(report);

        // 6. Save photos as attachments if provided
        if (!files.isEmpty()) {
            savePhotos(savedReport, currentUserId, files);
        }

        // 7. Stop current stage execution cleanly (only if IN_PROCESS; never mutate a NOT_STARTED stage)
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        if (current != null && current.getStatus() == StageExecutionStatus.IN_PROCESS) {
            if (current.getWorker() == null && reporter != null) {
                current.setWorker(reporter);
            }
            if (current.getStartedAt() == null) {
                current.setStartedAt(LocalDateTime.now());
            }
            current.setCompletedAt(LocalDateTime.now());
            current.setStatus(StageExecutionStatus.STOPPED);
            current.setStopReason(description);
            int ngCount = "BOTH".equalsIgnoreCase(eyeVal) ? Math.min(2, lenses.size()) : 1;
            current.setNgQty(ngCount);
            stageExecutionRepository.save(current);
        }

        return DefectReportResponse.from(savedReport);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DefectReportDetailResponse> getDefectReports(
            String statusCodes, String decision, String keyword, Long jobId, Pageable pageable) {

        List<DefectReport> all = defectReportRepository.findAll();
        List<DefectReportDetailResponse> mapped = all.stream()
                .filter(report -> {
                    if (jobId != null) {
                        Long rJobId = report.getProductionJob() != null ? report.getProductionJob().getId() : null;
                        if (!jobId.equals(rJobId)) return false;
                    }
                    return true;
                })
                .map(this::mapToDetailResponse)
                .filter(resp -> {
                    if (statusCodes != null && !statusCodes.isBlank()) {
                        List<String> statuses = Arrays.stream(statusCodes.split(","))
                                .map(String::trim)
                                .toList();
                        if (!statuses.contains(resp.getStatus())) return false;
                    }
                    if (decision != null && !decision.isBlank() && !"ALL".equalsIgnoreCase(decision)) {
                        String decVal = resp.getDecision() != null ? resp.getDecision().getDecision() : null;
                        if (decVal == null) return false;
                        boolean match = decision.equalsIgnoreCase(decVal)
                                || ("REMAKE".equalsIgnoreCase(decision) && "NEW_BLANK".equalsIgnoreCase(decVal))
                                || ("NEW_BLANK".equalsIgnoreCase(decision) && "REMAKE".equalsIgnoreCase(decVal))
                                || ("REWORK".equalsIgnoreCase(decision) && "SAME_LENS".equalsIgnoreCase(decVal))
                                || ("SAME_LENS".equalsIgnoreCase(decision) && "REWORK".equalsIgnoreCase(decVal));
                        if (!match) return false;
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String kw = keyword.toLowerCase();
                        boolean match = (resp.getOrderCode() != null && resp.getOrderCode().toLowerCase().contains(kw))
                                || (resp.getJobNumber() != null && resp.getJobNumber().toLowerCase().contains(kw))
                                || (resp.getDefectCode() != null && resp.getDefectCode().getName() != null && resp.getDefectCode().getName().toLowerCase().contains(kw));
                        if (!match) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> {
                    if (b.getReportedAt() == null) return -1;
                    if (a.getReportedAt() == null) return 1;
                    return b.getReportedAt().compareTo(a.getReportedAt());
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), mapped.size());
        List<DefectReportDetailResponse> pagedList = (start <= end && start < mapped.size())
                ? mapped.subList(start, end)
                : Collections.emptyList();

        return new PageImpl<>(pagedList, pageable, mapped.size());
    }

    @Override
    @Transactional(readOnly = true)
    public DefectReportDetailResponse getDefectReportDetail(Long id) {
        DefectReport report = defectReportRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect report not found: " + id));
        return mapToDetailResponse(report);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPhotoFile getPhoto(Long reportId, Long photoId) {
        Attachment photo = attachmentRepository.findByIdAndDefectReportId(photoId, reportId)
                .orElseThrow(ResourceNotFoundException::new);
        if (photo.getMimeType() == null || !PHOTO_TYPES.contains(photo.getMimeType())) {
            throw new ResourceNotFoundException();
        }
        return new OrderPhotoFile(fileStorageService.load(photo.getFileUrl()), photo.getFileName(), photo.getMimeType());
    }

    /** Empty parts are ignored; a wrong type, size or count refuses the whole report before anything is saved. */
    private List<MultipartFile> requireValidPhotos(List<MultipartFile> photos) {
        List<MultipartFile> files = photos == null ? List.of()
                : photos.stream().filter(photo -> photo != null && !photo.isEmpty()).toList();
        String message = null;
        if (files.size() > MAX_PHOTO_COUNT) {
            message = "Up to " + MAX_PHOTO_COUNT + " photos.";
        } else if (files.stream().anyMatch(file -> file.getContentType() == null || !PHOTO_TYPES.contains(file.getContentType()))) {
            message = "Photos must be JPG, PNG or WEBP.";
        } else if (files.stream().anyMatch(file -> file.getSize() > MAX_PHOTO_BYTES)) {
            message = "Each photo must be at most 5 MB.";
        }
        if (message != null) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("photos", message)));
        }
        return files;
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
        if (lenses == null || lenses.isEmpty()) return Collections.emptyList();
        if ("BOTH".equalsIgnoreCase(eye) || eye == null || eye.isBlank()) {
            return lenses;
        }
        List<JobLens> filtered = lenses.stream()
                .filter(l -> l.getOrderEye() != null && l.getOrderEye().getSide() != null
                        && l.getOrderEye().getSide().name().equalsIgnoreCase(eye))
                .toList();
        return filtered.isEmpty() ? lenses : filtered;
    }

    private DefectReportDetailResponse mapToDetailResponse(DefectReport report) {
        Optional<LabDisposition> dispOpt = labDispositionRepository.findByDefectReportId(report.getId());
        String status = dispOpt.isPresent() ? "DECIDED" : "AWAITING_LAB_DECISION";

        ProductionJob job = report.getProductionJob();
        List<JobLens> lenses = job != null ? jobLensRepository.findByProductionJobId(job.getId()) : Collections.emptyList();
        String eye = report.getEye() != null ? report.getEye() : "BOTH";

        DefectReportDetailResponse.NamedItem defectCode = report.getDefectCode() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getDefectCode().getId())
                        .code(report.getDefectCode().getCode())
                        .name(report.getDefectCode().getName())
                        .build() : null;

        DefectReportDetailResponse.NamedItem originStage = report.getResponsibleStage() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getResponsibleStage().getId())
                        .code(report.getResponsibleStage().getStageCode())
                        .name(report.getResponsibleStage().getName())
                        .stageCode(report.getResponsibleStage().getStageCode())
                        .stageName(report.getResponsibleStage().getName())
                        .build() : null;

        DefectReportDetailResponse.NamedItem responsible = report.getResponsibleWorker() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getResponsibleWorker().getId())
                        .code(report.getResponsibleWorker().getEmployeeCode() != null
                                ? report.getResponsibleWorker().getEmployeeCode()
                                : "EMP" + report.getResponsibleWorker().getId())
                        .employeeId(report.getResponsibleWorker().getId())
                        .name(report.getResponsibleWorker().getFullName())
                        .build() : null;

        DefectReportDetailResponse.DecisionInfo decisionInfo = dispOpt.map(disp -> {
            String decisionCode = disp.getDecision() != null ? disp.getDecision().name() : null;
            DefectReportDetailResponse.NamedItem reworkStage = disp.getReturnStage() != null ?
                    DefectReportDetailResponse.NamedItem.builder()
                            .id(disp.getReturnStage().getId())
                            .code(disp.getReturnStage().getStageCode())
                            .name(disp.getReturnStage().getName())
                            .stageCode(disp.getReturnStage().getStageCode())
                            .stageName(disp.getReturnStage().getName())
                            .build() : null;
            String newJobNo = disp.getRemakeJob() != null ? disp.getRemakeJob().getJobNo() : null;
            String decidedByName = disp.getDecidedBy() != null ? disp.getDecidedBy().getUsername() : "Lab Leader";
            return DefectReportDetailResponse.DecisionInfo.builder()
                    .decision(decisionCode)
                    .eye(disp.getEye())
                    .reworkStage(reworkStage)
                    .newJobNumber(newJobNo)
                    .reason(disp.getReason())
                    .decidedBy(decidedByName)
                    .decidedAt(disp.getDecidedAt())
                    .build();
        }).orElse(null);

        Long orderId = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null)
                ? job.getOrderItem().getRxOrder().getId() : null;
        String orderCode = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null)
                ? job.getOrderItem().getRxOrder().getOrderCode() : null;
        String priority = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null &&
                job.getOrderItem().getRxOrder().isUrgent())
                ? "URGENT" : "NORMAL";
        Long itemId = (job != null && job.getOrderItem() != null) ? job.getOrderItem().getId() : null;
        Long lensId = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null)
                ? job.getOrderItem().getLensProduct().getId() : null;
        String lensName = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null)
                ? job.getOrderItem().getLensProduct().getNameDaisy() : "Standard Lens";

        String coatingName = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null)
                ? job.getOrderItem().getLensProduct().getCoating().getName() : null;

        boolean skipArCoat = false;
        if (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null) {
            skipArCoat = !job.getOrderItem().getLensProduct().getCoating().isHasArCoat();
        }

        String checkpoint = (report.getQcInspection() != null && report.getQcInspection().getCheckpoint() != null)
                ? report.getQcInspection().getCheckpoint().name() : null;

        String reportedByName = report.getReportedBy() != null ? report.getReportedBy().getFullName() : "Worker";

        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (job != null && job.getOrderItem() != null && job.getOrderItem().getEyes() != null) {
            for (OrderEye eyeItem : job.getOrderItem().getEyes()) {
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

        List<Long> routeStageIds = new ArrayList<>();
        boolean arCoated = false;
        JobStageResponse currentJobStage = null;
        if (job != null) {
            List<StageExecution> execs = StageExecutionPolicy.latestBySeq(
                    stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
            for (StageExecution exec : execs) {
                if (exec.getStage() != null && !routeStageIds.contains(exec.getStage().getId())) {
                    routeStageIds.add(exec.getStage().getId());
                }
            }
            arCoated = execs.stream().anyMatch(e -> e.getStage() != null && e.getStage().getStageNo() != null
                    && e.getStage().getStageNo() == 4 && e.getStatus() == StageExecutionStatus.FINISHED);

            StageExecution currentExec = execs.stream()
                    .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS || e.getStatus() == StageExecutionStatus.STOPPED)
                    .findFirst()
                    .orElse(execs.stream().filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED).findFirst().orElse(null));
            if (currentExec != null && currentExec.getStage() != null) {
                currentJobStage = JobStageResponse.builder()
                        .id(currentExec.getStage().getId())
                        .stageCode(currentExec.getStage().getStageCode())
                        .stageName(currentExec.getStage().getName())
                        .seqNo(currentExec.getSeq())
                        .stageNo(currentExec.getStage() != null ? currentExec.getStage().getStageNo() : null)
                        .build();
            }
        }

        if (routeStageIds.isEmpty()) {
            List<ProductionStage> allStages = productionStageRepository.findAllByOrderByStageNoAsc();
            for (ProductionStage stage : allStages) {
                routeStageIds.add(stage.getId());
            }
        }
        if (currentJobStage == null) {
            currentJobStage = JobStageResponse.builder().id(2L).stageCode("SURFACE").stageName("Surface").seqNo(2).stageNo(2).build();
        }

        String blankCode = lenses.stream()
                .filter(l -> l.getBlank() != null)
                .map(l -> l.getBlank().getBlankCode())
                .findFirst()
                .orElse(null);

        String qcRec = (report.getQcRecommendation() != null && !report.getQcRecommendation().isBlank())
                ? report.getQcRecommendation() : "REWORK";

        List<DefectReportDetailResponse.PhotoInfo> photos = attachmentRepository.findByDefectReportId(report.getId()).stream()
                .map(photo -> new DefectReportDetailResponse.PhotoInfo(photo.getId(), photo.getFileName()))
                .toList();

        String confirmedByName = null;
        LocalDateTime confirmedAt = null;
        if (report.getQcInspection() != null) {
            confirmedByName = report.getQcInspection().getInspectedBy() != null
                    ? report.getQcInspection().getInspectedBy().getFullName()
                    : "QC Inspector";
            confirmedAt = report.getQcInspection().getInspectedAt();
        }

        int originStageNo = (report.getResponsibleStage() != null && report.getResponsibleStage().getStageNo() != null)
                ? report.getResponsibleStage().getStageNo() : 2;
        String failLevel = report.getQcInspection() != null && report.getQcInspection().getCheckpoint() != null
                ? (report.getQcInspection().getCheckpoint() == QcCheckpoint.QC2 ? "FAIL_2" : "FAIL_1")
                : (originStageNo > 2 ? "FAIL_2" : "FAIL_1");

        List<DefectReportDetailResponse.InspectionInfo> inspectionInfos = buildInspectionInfos(report, lenses);

        return DefectReportDetailResponse.builder()
                .id(report.getId())
                .status(status)
                .source(report.getSource() != null ? report.getSource().name() : "QC")
                .checkpoint(checkpoint)
                .failLevel(failLevel)
                .qcRecommendation(qcRec)
                .orderId(orderId)
                .orderCode(orderCode)
                .priority(priority)
                .itemId(itemId)
                .lensId(lensId)
                .lensName(lensName)
                .coatingName(coatingName)
                .skipArCoat(skipArCoat)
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
                .reportedBy(reportedByName)
                .reportedAt(report.getReportedAt())
                .confirmedBy(confirmedByName)
                .confirmedAt(confirmedAt)
                .decision(decisionInfo)
                .blankCode(blankCode)
                .reworkCount(job != null && job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .arCoated(arCoated)
                .prescription(prescription)
                .inspections(inspectionInfos)
                .build();
    }

    private List<DefectReportDetailResponse.InspectionInfo> buildInspectionInfos(DefectReport report, List<JobLens> lenses) {
        if (report.getQcInspection() == null) {
            return Collections.emptyList();
        }
        QcCheckpoint gateCp = report.getQcInspection().getCheckpoint();
        List<DefectReportDetailResponse.InspectionInfo> result = new ArrayList<>();
        List<JobLens> sortedLenses = lenses.stream()
                .sorted(Comparator.comparing(l -> l.getOrderEye() != null && l.getOrderEye().getSide() != null
                        ? l.getOrderEye().getSide().ordinal() : 0))
                .toList();
        for (JobLens lens : sortedLenses) {
            List<QcInspection> history = qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(lens.getId());
            if (history == null || history.isEmpty()) continue;
            history.stream()
                    .filter(qi -> gateCp == null || qi.getCheckpoint() == gateCp)
                    .findFirst()
                    .ifPresent(qi -> result.add(toInspectionInfo(qi, lens)));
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

    private QcCheckpoint resolveCheckpoint(Map<String, Object> inspectionMap, List<JobLens> lenses, int stageNo) {
        if (inspectionMap != null && inspectionMap.get("checkpoint") != null) {
            String cpStr = inspectionMap.get("checkpoint").toString().trim().toUpperCase();
            if ("QC2".equals(cpStr)) return QcCheckpoint.QC2;
            if ("QC1".equals(cpStr)) return QcCheckpoint.QC1;
        }
        if (lenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC2)) return QcCheckpoint.QC2;
        if (lenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC1)) return QcCheckpoint.QC1;
        return stageNo > 2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;
    }

    private Map<String, Map<String, Object>> extractInspectionEyes(Map<String, Object> inspectionMap) {
        Map<String, Map<String, Object>> byEye = new HashMap<>();
        if (inspectionMap == null) return byEye;
        Object rawEyes = inspectionMap.get("eyes") != null ? inspectionMap.get("eyes") : inspectionMap.get("inspections");
        if (rawEyes instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = toStringKeyMap(m);
                    Object eyeKey = entry.get("eye");
                    if (eyeKey != null) {
                        byEye.put(eyeKey.toString().trim().toUpperCase(), entry);
                    }
                }
            }
        }
        return byEye;
    }

    private Map<String, Object> toStringKeyMap(Map<?, ?> source) {
        Map<String, Object> target = new HashMap<>();
        source.forEach((k, v) -> {
            if (k != null) target.put(k.toString(), v);
        });
        return target;
    }

    private BigDecimal parseDecimal(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        try { return new BigDecimal(value.toString().trim()); } catch (Exception ignored) { return null; }
    }

    private Integer parseInteger(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        try { return Integer.valueOf(value.toString().trim()); } catch (Exception ignored) { return null; }
    }
}
