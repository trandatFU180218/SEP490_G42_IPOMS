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
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import vn.ipoms.dto.request.quality.ConfirmDefectRequest;
import vn.ipoms.dto.request.quality.DismissDefectRequest;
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
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.quality.DefectReportService;

import java.math.BigDecimal;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefectReportServiceImpl implements DefectReportService {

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
    private final OrderStateMachineService orderStateMachineService;

    @Override
    @Transactional
    public DefectReportResponse reportDefect(Long jobId, Map<String, Object> body, List<MultipartFile> photos, Long currentUserId) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Production job not found: " + jobId));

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

        Long reporterId = currentUserId != null ? currentUserId : 1L;
        Employee reporter = employeeRepository.findByUserId(reporterId)
                .orElseGet(() -> employeeRepository.findById(reporterId).orElse(null));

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

        // 4. Determine stage & inspection type (QC vs Worker)
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS
                        || e.getStatus() == StageExecutionStatus.NOT_STARTED)
                .findFirst()
                .orElse(null);

        boolean isQc = false;
        if (reporter != null && "QC".equalsIgnoreCase(reporter.getDepartment())) {
            isQc = true;
        } else if (primaryLens.getLensStatus() == LensStatus.WAITING_QC1
                || primaryLens.getLensStatus() == LensStatus.WAITING_QC2
                || (current != null && current.getStage() != null &&
                    ("QC1".equalsIgnoreCase(current.getStage().getName()) || "QC2".equalsIgnoreCase(current.getStage().getName())))) {
            isQc = true;
        }

        QcInspection savedInspection = null;
        String qcRecommendation = body.get("qcRecommendation") != null ? body.get("qcRecommendation").toString().trim().toUpperCase() : null;

        int stageNo = (responsibleStage != null && responsibleStage.getStageNo() != null)
                ? responsibleStage.getStageNo() : 2;
        boolean isFail2 = stageNo > 2;
        LensStatus failStatus = isFail2 ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
        QcCheckpoint cp = isFail2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;

        if (isQc) {
            // Record primary QC inspection (FAIL)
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

            // Update lens status for all affected lenses (only QC fail sets lens status to FAIL_1/FAIL_2)
            for (JobLens l : affectedLenses) {
                l.setLensStatus(failStatus);
                jobLensRepository.save(l);
            }
        }

        // 5. Create DefectReport linked to ProductionJob and eye
        DefectReport report = DefectReport.builder()
                .productionJob(job)
                .qcInspection(savedInspection)
                .source(isQc ? DefectSource.QC : DefectSource.WORKER)
                .eye(eyeVal)
                .qcRecommendation(qcRecommendation != null && !qcRecommendation.isBlank() ? qcRecommendation : "REWORK")
                .defectCode(defectCode)
                .description(description)
                .responsibleStage(responsibleStage)
                .responsibleWorker(responsibleWorker)
                .reportedBy(reporter)
                .build();

        DefectReport savedReport = defectReportRepository.save(report);

        // 6. Save photos as attachments if provided
        if (photos != null && !photos.isEmpty()) {
            User uploader = userRepository.findById(reporterId).orElse(null);
            for (MultipartFile photo : photos) {
                if (photo == null || photo.isEmpty()) continue;
                try {
                    String originalName = photo.getOriginalFilename();
                    Attachment attachment = Attachment.builder()
                            .fileUrl("/uploads/defects/" + System.currentTimeMillis() + "_" + (originalName != null ? originalName : "photo.jpg"))
                            .fileName(originalName != null ? originalName : "photo.jpg")
                            .mimeType(photo.getContentType())
                            .fileSize((int) photo.getSize())
                            .defectReport(savedReport)
                            .uploadedBy(uploader)
                            .build();
                    attachmentRepository.save(attachment);
                } catch (Exception ex) {
                    log.warn("Failed to save attachment for defect report {}: {}", savedReport.getId(), ex.getMessage());
                }
            }
        }

        // 7. Stop current stage execution cleanly
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        if (current != null) {
            if (current.getWorker() == null && reporter != null) {
                current.setWorker(reporter);
            }
            if (current.getStartedAt() == null) {
                current.setStartedAt(java.time.LocalDateTime.now());
            }
            current.setCompletedAt(java.time.LocalDateTime.now());
            current.setStatus(StageExecutionStatus.STOPPED);
            current.setStopReason(description);
            int ngCount = "BOTH".equalsIgnoreCase(eyeVal) ? Math.min(2, lenses.size()) : 1;
            current.setNgQty(ngCount);
            stageExecutionRepository.save(current);
        }

        // 8. Transition order status to RETURNED if linked and IN_PROCESS
        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            var rxOrder = job.getOrderItem().getRxOrder();
            if (rxOrder.getOrderStatus() != null && OrderStatusCode.IN_PROCESS.name().equals(rxOrder.getOrderStatus().getCode())) {
                try {
                    orderStateMachineService.transition(rxOrder.getId(), OrderStatusCode.RETURNED,
                            (isQc ? "QC Fail: " : "Worker Defect: ") + defectCode.getName(), reporterId);
                } catch (Exception ex) {
                    log.warn("Failed to transition order status to RETURNED: {}", ex.getMessage());
                }
            }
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
    @Transactional
    public DefectReportDetailResponse confirmDefect(Long reportId, ConfirmDefectRequest request, Long currentUserId) {
        DefectReport report = defectReportRepository.findById(reportId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy báo cáo lỗi: " + reportId));

        if (request != null) {
            if (request.getDefectCodeId() != null) {
                DefectCode dc = defectCodeRepository.findById(request.getDefectCodeId()).orElse(report.getDefectCode());
                report.setDefectCode(dc);
            }
            if (request.getEye() != null && !request.getEye().isBlank()) {
                String eye = request.getEye().trim().toUpperCase();
                if ("R".equalsIgnoreCase(eye) || "L".equalsIgnoreCase(eye) || "BOTH".equalsIgnoreCase(eye)) {
                    report.setEye(eye);
                }
            }
            if (request.getOriginStageId() != null) {
                ProductionStage ps = productionStageRepository.findById(request.getOriginStageId()).orElse(report.getResponsibleStage());
                report.setResponsibleStage(ps);
            }
            if (request.getResponsibleEmployeeId() != null) {
                Employee emp = employeeRepository.findById(request.getResponsibleEmployeeId()).orElse(null);
                report.setResponsibleWorker(emp);
            }
            if (request.getDescription() != null && !request.getDescription().isBlank()) {
                report.setDescription(request.getDescription());
            }
            if (request.getQcRecommendation() != null && !request.getQcRecommendation().isBlank()) {
                report.setQcRecommendation(request.getQcRecommendation().trim().toUpperCase());
            }
        }

        // Ensure qcRecommendation is valid for DB check constraint (only REWORK or REMAKE)
        if (report.getQcRecommendation() == null || (!"REWORK".equalsIgnoreCase(report.getQcRecommendation()) && !"REMAKE".equalsIgnoreCase(report.getQcRecommendation()))) {
            report.setQcRecommendation("REWORK");
        }

        Employee inspector = employeeRepository.findByUserId(currentUserId)
                .orElseGet(() -> employeeRepository.findById(currentUserId)
                        .orElseGet(() -> employeeRepository.findAll().stream()
                                .filter(e -> "QUALITY".equalsIgnoreCase(e.getDepartment()) || "QC".equalsIgnoreCase(e.getDepartment()))
                                .findFirst()
                                .orElse(null)));

        ProductionJob job = report.getProductionJob();
        List<JobLens> lenses = job != null ? jobLensRepository.findByProductionJobId(job.getId()) : Collections.emptyList();
        List<JobLens> affectedLenses = getAffectedLenses(lenses, report.getEye());
        JobLens primaryLens = affectedLenses.isEmpty() ? (lenses.isEmpty() ? null : lenses.get(0)) : affectedLenses.get(0);

        int stageNo = (report.getResponsibleStage() != null && report.getResponsibleStage().getStageNo() != null)
                ? report.getResponsibleStage().getStageNo() : 2;
        boolean isFail2 = stageNo > 2;
        LensStatus failStatus = isFail2 ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
        QcCheckpoint cp = isFail2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;

        if (primaryLens != null) {
            QcInspection inspection = QcInspection.builder()
                    .jobLens(primaryLens)
                    .checkpoint(cp)
                    .result(QcResult.FAIL)
                    .measuredSph(BigDecimal.ZERO)
                    .measuredCyl(BigDecimal.ZERO)
                    .measuredAxis(0)
                    .remarks(report.getDescription())
                    .inspectedBy(inspector)
                    .build();
            QcInspection savedInspection = qcInspectionRepository.save(inspection);
            report.setQcInspection(savedInspection);
        }

        for (JobLens l : affectedLenses) {
            l.setLensStatus(failStatus);
            jobLensRepository.save(l);
        }

        DefectReport saved = defectReportRepository.save(report);
        return mapToDetailResponse(saved);
    }

    @Override
    @Transactional
    public DefectReportDetailResponse dismissDefect(Long reportId, DismissDefectRequest request, Long currentUserId) {
        DefectReport report = defectReportRepository.findById(reportId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy báo cáo lỗi: " + reportId));

        // Tạo sẵn response trước khi xóa
        DefectReportDetailResponse resp = mapToDetailResponse(report);
        resp.setStatus("DISMISSED");

        // Khôi phục lại trạng thái Job & lenses & stage execution
        ProductionJob job = report.getProductionJob();
        if (job != null) {
            job.setStatus(ProductionJobStatus.ACTIVE);
            productionJobRepository.save(job);

            List<StageExecution> execs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
            boolean isRework = execs.stream().anyMatch(StageExecution::isRework);
            LensStatus normalStatus = isRework ? LensStatus.REWORK : LensStatus.IN_PRODUCTION;

            List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
            for (JobLens l : lenses) {
                l.setLensStatus(normalStatus);
                jobLensRepository.save(l);
            }

            for (StageExecution exec : execs) {
                if (exec.getStatus() == StageExecutionStatus.STOPPED) {
                    exec.setStatus(StageExecutionStatus.IN_PROCESS);
                    exec.setStopReason(null);
                    exec.setNgQty(0);
                    stageExecutionRepository.save(exec);
                }
            }

            if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
                var rxOrder = job.getOrderItem().getRxOrder();
                if (rxOrder.getOrderStatus() != null && OrderStatusCode.RETURNED.name().equalsIgnoreCase(rxOrder.getOrderStatus().getCode())) {
                    try {
                        orderStateMachineService.transition(rxOrder.getId(), OrderStatusCode.IN_PROCESS, "QC dismissed worker self-check defect", currentUserId);
                    } catch (Exception ex) {
                        log.warn("Failed to transition order status back to IN_PROCESS after dismissal: {}", ex.getMessage());
                    }
                }
            }
        }

        // Xóa attachments liên quan
        try {
            var attachments = attachmentRepository.findByDefectReportId(report.getId());
            if (attachments != null && !attachments.isEmpty()) {
                attachmentRepository.deleteAll(attachments);
            }
        } catch (Exception ex) {
            log.warn("Failed to delete attachments for defect report {}: {}", report.getId(), ex.getMessage());
        }

        // Người dùng yêu cầu: không phải lỗi thì không lưu report nào cả -> Xóa hẳn DefectReport
        defectReportRepository.delete(report);

        return resp;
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
        String status;
        DefectReportDetailResponse.DismissalInfo dismissalInfo = null;

        if (dispOpt.isPresent()) {
            status = "DECIDED";
        } else if ("DISMISSED".equalsIgnoreCase(report.getQcRecommendation())) {
            status = "DISMISSED";
            String dismissalReason = "Dismissed by QC";
            String dismissedByName = "QC Inspector";
            if (report.getDescription() != null && report.getDescription().contains("[DISMISSED")) {
                int sIdx = report.getDescription().indexOf("[DISMISSED");
                int eIdx = report.getDescription().indexOf("]", sIdx);
                dismissalReason = eIdx > sIdx ? report.getDescription().substring(sIdx + 1, eIdx) : report.getDescription().substring(sIdx + 1);
            }
            dismissalInfo = DefectReportDetailResponse.DismissalInfo.builder()
                    .reason(dismissalReason)
                    .dismissedBy(dismissedByName)
                    .dismissedAt(report.getReportedAt())
                    .build();
        } else if (report.getSource() == DefectSource.WORKER && report.getQcInspection() == null) {
            status = "WAITING_QC_CONFIRMATION";
        } else {
            status = "AWAITING_LAB_DECISION";
        }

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
                ? report.getQcInspection().getCheckpoint().name() : "QC1";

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
            List<StageExecution> execs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
            for (StageExecution exec : execs) {
                if (exec.getStage() != null) {
                    routeStageIds.add(exec.getStage().getId());
                }
            }
            arCoated = execs.stream().anyMatch(e -> e.getStage() != null && e.getStage().getStageNo() == 5 && e.getStatus() == StageExecutionStatus.FINISHED);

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
            currentJobStage = JobStageResponse.builder().id(2L).stageCode("SURFACE").stageName("Surface").seqNo(2).build();
        }

        String blankCode = lenses.stream()
                .filter(l -> l.getBlank() != null)
                .map(l -> l.getBlank().getBlankCode())
                .findFirst()
                .orElse(null);

        String qcRec = (report.getQcRecommendation() != null && !report.getQcRecommendation().isBlank())
                ? report.getQcRecommendation() : "REWORK";

        int photoCount = 0;
        try {
            photoCount = attachmentRepository.findByDefectReportId(report.getId()).size();
        } catch (Exception ignored) {}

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
        String failLevel = originStageNo > 2 ? "FAIL_2" : "FAIL_1";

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
                .photoCount(photoCount)
                .reportedBy(reportedByName)
                .reportedAt(report.getReportedAt())
                .confirmedBy(confirmedByName)
                .confirmedAt(confirmedAt)
                .decision(decisionInfo)
                .dismissal(dismissalInfo)
                .blankCode(blankCode)
                .reworkCount(job != null && job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .arCoated(arCoated)
                .prescription(prescription)
                .build();
    }
}
