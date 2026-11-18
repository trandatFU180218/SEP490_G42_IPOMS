package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.quality.QcInspectionService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QcInspectionServiceImpl implements QcInspectionService {

    private final QcInspectionRepository qcInspectionRepository;
    private final DefectReportRepository defectReportRepository;
    private final DefectGroupRepository defectGroupRepository;
    private final DefectCodeRepository defectCodeRepository;
    private final JobLensRepository jobLensRepository;
    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;
    private final EmployeeRepository employeeRepository;
    private final OrderStateMachineService orderStateMachineService;

    @Override
    @Transactional(readOnly = true)
    public JobLens getLensInspectionDetail(Long jobLensId) {
        return jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Override
    @Transactional
    public QcInspection submitQcPass(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, String remarks, Long qcEmployeeId) {
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);

        Employee inspector = employeeRepository.findByUserId(qcEmployeeId)
                .orElseGet(() -> employeeRepository.findById(qcEmployeeId)
                        .orElseThrow(ResourceNotFoundException::new));

        QcInspection inspection = QcInspection.builder()
                .jobLens(lens)
                .checkpoint(checkpoint)
                .result(QcResult.PASS)
                .measuredSph(sph)
                .measuredCyl(cyl)
                .measuredAxis(axis)
                .remarks(remarks)
                .inspectedBy(inspector)
                .build();

        QcInspection saved = qcInspectionRepository.save(inspection);

        // Update lens status
        lens.setLensStatus(checkpoint == QcCheckpoint.QC1 ? LensStatus.PASS_1 : LensStatus.PASS_2);
        jobLensRepository.save(lens);

        // Kiểm tra điều kiện mở công đoạn tiếp theo khi đủ tròng QC PASS
        advanceAfterQcPass(lens.getProductionJob(), checkpoint, inspector);

        return saved;
    }

    @Override
    @Transactional
    public ProductionJob passJobQc(Long jobId, Long qcEmployeeId) {
        return passJobQc(jobId, qcEmployeeId, null);
    }

    @Override
    @Transactional
    public ProductionJob passJobQc(Long jobId, Long qcEmployeeId, java.util.Map<String, Object> body) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(jobId);
        if (lenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "JOB không có tròng kính nào");
        }

        Employee inspector = employeeRepository.findByUserId(qcEmployeeId)
                .orElseGet(() -> employeeRepository.findById(qcEmployeeId).orElse(null));
        Long inspectorId = inspector != null ? inspector.getId() : 1L;

        // Xác định QC checkpoint:
        // Nếu có tròng đang WAITING_QC2 hoặc PASS_2 -> QC2, ngược lại -> QC1
        boolean isQc2 = lenses.stream().anyMatch(l ->
                l.getLensStatus() == LensStatus.WAITING_QC2 || l.getLensStatus() == LensStatus.PASS_2);
        QcCheckpoint cp = isQc2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;

        // Parse readings from body if present (accepts "eyes" or "inspections")
        java.util.Map<String, java.util.Map<String, Object>> readingsByEye = new java.util.HashMap<>();
        Object eyeListObj = (body != null) ? (body.get("eyes") != null ? body.get("eyes") : body.get("inspections")) : null;
        if (eyeListObj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof java.util.Map<?, ?> m) {
                    Object eyeKey = m.get("eye");
                    if (eyeKey != null) {
                        java.util.Map<String, Object> eyeMap = new java.util.HashMap<>();
                        m.forEach((k, v) -> eyeMap.put(k.toString(), v));
                        readingsByEye.put(eyeKey.toString().toUpperCase(), eyeMap);
                    }
                }
            }
        }

        for (JobLens l : lenses) {
            String eye = (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                    ? l.getOrderEye().getSide().name().toUpperCase() : "";
            java.util.Map<String, Object> reading = readingsByEye.get(eye);

            BigDecimal sph = BigDecimal.ZERO;
            BigDecimal cyl = BigDecimal.ZERO;
            Integer axis = 0;
            String remarks = "QC Passed";

            if (reading != null) {
                if (reading.get("measuredSph") != null) {
                    try { sph = new BigDecimal(reading.get("measuredSph").toString()); } catch (Exception ignored) {}
                }
                if (reading.get("measuredCyl") != null) {
                    try { cyl = new BigDecimal(reading.get("measuredCyl").toString()); } catch (Exception ignored) {}
                }
                if (reading.get("measuredAxis") != null) {
                    try { axis = Integer.valueOf(reading.get("measuredAxis").toString()); } catch (Exception ignored) {}
                }
                if (reading.get("remarks") != null) {
                    remarks = reading.get("remarks").toString();
                }
            }

            submitQcPass(l.getId(), cp, sph, cyl, axis, remarks, inspectorId);
        }

        return productionJobRepository.findById(jobId).orElse(job);
    }

    private void advanceAfterQcPass(ProductionJob job, QcCheckpoint checkpoint, Employee inspector) {
        if (job == null) return;
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());

        if (checkpoint == QcCheckpoint.QC1) {
            boolean allPass1 = lenses.stream().allMatch(l -> l.getLensStatus() == LensStatus.PASS_1);
            if (allPass1) {
                // QC1 PASS đủ các tròng của JOB: Mở công đoạn 3 (Hard Coat)
                // Đảm bảo Stage 2 (Surface) hoặc stage QC đã kết thúc
                List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
                for (StageExecution exec : executions) {
                    if (exec.getStage() != null) {
                        int sno = exec.getStage().getStageNo();
                        if (sno == 2) {
                            if (exec.getStatus() != StageExecutionStatus.FINISHED) {
                                exec.setStatus(StageExecutionStatus.FINISHED);
                                if (exec.getStartedAt() == null) exec.setStartedAt(LocalDateTime.now());
                                exec.setCompletedAt(LocalDateTime.now());
                                if (exec.getWorker() == null && inspector != null) exec.setWorker(inspector);
                                stageExecutionRepository.save(exec);
                            }
                        }
                    }
                }
                // Lúc này tròng đã chuyển thành PASS_1 (không còn WAITING_QC1),
                // công đoạn 3 đang NOT_STARTED đã có thể bắt đầu khi thợ quét.
            }
        } else if (checkpoint == QcCheckpoint.QC2) {
            boolean allPass2 = lenses.stream().allMatch(l -> l.getLensStatus() == LensStatus.PASS_2);
            if (allPass2) {
                // QC2 PASS đủ các tròng của JOB: Hoàn thành sản xuất JOB
                job.setStatus(ProductionJobStatus.COMPLETED);
                productionJobRepository.save(job);

                // Cập nhật stage execution của Stage 5 (Printing & Packing) nếu chưa FINISHED
                List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
                for (StageExecution exec : executions) {
                    if (exec.getStage() != null) {
                        int sno = exec.getStage().getStageNo();
                        if (sno == 5) {
                            if (exec.getStatus() != StageExecutionStatus.FINISHED) {
                                exec.setStatus(StageExecutionStatus.FINISHED);
                                if (exec.getStartedAt() == null) exec.setStartedAt(LocalDateTime.now());
                                exec.setCompletedAt(LocalDateTime.now());
                                if (exec.getWorker() == null && inspector != null) exec.setWorker(inspector);
                                stageExecutionRepository.save(exec);
                            }
                        }
                    }
                }
                // Khi toàn bộ đơn hàng đạt QC2 PASS thì đơn hàng sẵn sàng vào hàng chờ đóng gói (UC-WK-05)
            }
        }
    }

    @Override
    @Transactional
    public DefectReport submitQcFail(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, Long defectCodeId, Long responsibleStageId, String description, Long qcEmployeeId) {
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);

        Employee inspector = employeeRepository.findById(qcEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);

        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionStage responsibleStage = productionStageRepository.findById(responsibleStageId)
                .orElseThrow(ResourceNotFoundException::new);

        // Create QC inspection record
        QcInspection inspection = QcInspection.builder()
                .jobLens(lens)
                .checkpoint(checkpoint)
                .result(QcResult.FAIL)
                .measuredSph(sph)
                .measuredCyl(cyl)
                .measuredAxis(axis)
                .remarks(description)
                .inspectedBy(inspector)
                .build();
        QcInspection savedInspection = qcInspectionRepository.save(inspection);

        // Update lens status
        lens.setLensStatus(checkpoint == QcCheckpoint.QC1 ? LensStatus.FAIL_1 : LensStatus.FAIL_2);
        jobLensRepository.save(lens);

        // Stop the production job and any in-process stage execution
        ProductionJob job = lens.getProductionJob();
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                exec.setStatus(StageExecutionStatus.STOPPED);
                exec.setStopReason("QC Fail: " + defectCode.getName());
                stageExecutionRepository.save(exec);
            }
        }

        // Create DefectReport
        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
        DefectReport report = DefectReport.builder()
                .productionJob(lens.getProductionJob())
                .eye(eye)
                .qcInspection(savedInspection)
                .source(DefectSource.QC)
                .defectCode(defectCode)
                .responsibleStage(responsibleStage)
                .description(description)
                .reportedBy(inspector)
                .build();

        DefectReport savedReport = defectReportRepository.save(report);

        // Transition order to RETURNED
        Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.RETURNED, "QC Fail: " + defectCode.getName(), null);

        return savedReport;
    }

    @Override
    @Transactional
    public DefectReport submitWorkerDefectReport(Long jobLensId, Long defectCodeId, Long responsibleStageId, String description, Long workerEmployeeId) {
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);

        Employee worker = employeeRepository.findById(workerEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);

        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionStage responsibleStage = productionStageRepository.findById(responsibleStageId)
                .orElseThrow(ResourceNotFoundException::new);

        LensStatus failStatus = (responsibleStage.getStageNo() > 2) ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
        lens.setLensStatus(failStatus);
        jobLensRepository.save(lens);

        ProductionJob job = lens.getProductionJob();
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                exec.setStatus(StageExecutionStatus.STOPPED);
                exec.setStopReason("Worker defect: " + defectCode.getName());
                stageExecutionRepository.save(exec);
            }
        }

        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
        DefectReport report = DefectReport.builder()
                .productionJob(lens.getProductionJob())
                .eye(eye)
                .source(DefectSource.WORKER)
                .defectCode(defectCode)
                .responsibleStage(responsibleStage)
                .responsibleWorker(worker)
                .description(description)
                .reportedBy(worker)
                .build();

        DefectReport savedReport = defectReportRepository.save(report);

        Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.RETURNED, "Worker reported defect: " + defectCode.getName(), null);

        return savedReport;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DefectReport> getDefectReports(Specification<DefectReport> spec, Pageable pageable) {
        return defectReportRepository.findAll(spec, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public DefectReport getDefectReportDetail(Long reportId) {
        return defectReportRepository.findWithDetailsById(reportId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DefectGroup> listDefectGroups() {
        return defectGroupRepository.findAllByOrderByCodeAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DefectCode> listDefectCodesByGroup(Long defectGroupId) {
        return defectCodeRepository.findByDefectGroupIdAndActiveTrue(defectGroupId);
    }
}
