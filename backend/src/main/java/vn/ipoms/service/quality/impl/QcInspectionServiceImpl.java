package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.LensStatus;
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
import vn.ipoms.service.production.QcGatePolicy;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.quality.QcInspectionService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
        List<StageExecution> runs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(lens.getProductionJob().getId());
        requireQcGateReady(lens, checkpoint, runs);

        Employee inspector = employeeRepository.findByUserId(qcEmployeeId)
                .orElseGet(() -> employeeRepository.findById(qcEmployeeId)
                        .orElseThrow(ResourceNotFoundException::new));

        return recordPass(lens, checkpoint, sph, cyl, axis, remarks, inspector);
    }

    @Override
    @Transactional
    public ProductionJob passJobQc(Long jobId, Long inspectorEmployeeId) {
        return passJobQc(jobId, inspectorEmployeeId, null);
    }

    @Override
    @Transactional
    public ProductionJob passJobQc(Long jobId, Long inspectorEmployeeId, QcJobPassRequest request) {
        // 1. Validate & load once (avoid per-lens DB re-fetches)
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(jobId);
        if (lenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "JOB không có tròng kính nào");
        }
        Employee inspector = employeeRepository.findById(inspectorEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);

        boolean isQc2 = false;
        for (JobLens lens : lenses) {
            if (lens.getLensStatus() == LensStatus.WAITING_QC2) {
                isQc2 = true;
                break;
            }
        }
        LensStatus waitingStatus = isQc2 ? LensStatus.WAITING_QC2 : LensStatus.WAITING_QC1;
        List<JobLens> waitingLenses = new ArrayList<>();
        for (JobLens lens : lenses) {
            if (lens.getLensStatus() == waitingStatus) {
                waitingLenses.add(lens);
            }
        }
        if (waitingLenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "JOB không có tròng kính đang chờ kiểm tra QC");
        }

        QcCheckpoint cp = isQc2 ? QcCheckpoint.QC2 : QcCheckpoint.QC1;
        List<StageExecution> runs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
        for (JobLens lens : waitingLenses) {
            requireQcGateReady(lens, cp, runs);
        }

        // 2. Execute: record PASS inspections for all waiting lenses
        Map<String, QcJobPassRequest.QcEyeReadingRequest> readingsByEye = indexEyeReadings(request);
        for (JobLens lens : waitingLenses) {
            String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                    ? lens.getOrderEye().getSide().name().toUpperCase() : "";
            QcJobPassRequest.QcEyeReadingRequest reading = readingsByEye.get(eye);

            BigDecimal sph = (reading != null && reading.getMeasuredSph() != null) ? reading.getMeasuredSph() : BigDecimal.ZERO;
            BigDecimal cyl = (reading != null && reading.getMeasuredCyl() != null) ? reading.getMeasuredCyl() : BigDecimal.ZERO;
            Integer axis = (reading != null && reading.getMeasuredAxis() != null) ? reading.getMeasuredAxis() : 0;
            String remarks = (reading != null && reading.getRemarks() != null) ? reading.getRemarks() : "QC Passed";

            recordPass(lens, cp, sph, cyl, axis, remarks, inspector);
        }
        return job;
    }

    @Override
    @Transactional
    public DefectReport submitQcFail(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, Long defectCodeId, Long responsibleStageId, String description, Long qcEmployeeId) {
        return submitQcFail(jobLensId, checkpoint, sph, cyl, axis, defectCodeId, responsibleStageId, null, description, qcEmployeeId);
    }

    @Override
    @Transactional
    public DefectReport submitQcFail(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, Long defectCodeId, Long responsibleStageId, Long responsibleWorkerId, String description, Long qcEmployeeId) {
        // 1. Validate
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionJob job = lens.getProductionJob();
        List<StageExecution> runs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        requireQcGateReady(lens, checkpoint, runs);

        if (responsibleWorkerId == null) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Báo cáo lỗi từ QC bắt buộc chọn nhân viên chịu trách nhiệm (MSG-QC-04)");
        }
        Employee responsibleWorker = employeeRepository.findById(responsibleWorkerId)
                .orElseThrow(() -> new AppException(ErrorCode.VALIDATION_FAILED,
                        "Không tìm thấy nhân viên chịu trách nhiệm: " + responsibleWorkerId));
        Employee inspector = employeeRepository.findById(qcEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);
        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionStage responsibleStage = productionStageRepository.findById(responsibleStageId)
                .orElseThrow(ResourceNotFoundException::new);

        // 2. Execute: save inspection, fail lens, stop job & in-process stages, save defect report
        QcInspection savedInspection = qcInspectionRepository.save(QcInspection.builder()
                .jobLens(lens)
                .checkpoint(checkpoint)
                .result(QcResult.FAIL)
                .measuredSph(sph)
                .measuredCyl(cyl)
                .measuredAxis(axis)
                .remarks(description)
                .inspectedBy(inspector)
                .build());

        lens.setLensStatus(checkpoint == QcCheckpoint.QC1 ? LensStatus.FAIL_1 : LensStatus.FAIL_2);
        jobLensRepository.save(lens);
        stopJobAndInProcessStages(job, runs, "QC Fail: " + defectCode.getName());

        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
        return defectReportRepository.save(DefectReport.builder()
                .productionJob(job)
                .eye(eye)
                .qcInspection(savedInspection)
                .source(DefectSource.QC)
                .defectCode(defectCode)
                .responsibleStage(responsibleStage)
                .responsibleWorker(responsibleWorker)
                .description(description)
                .reportedBy(inspector)
                .build());
    }

    @Override
    @Transactional
    public DefectReport submitWorkerDefectReport(Long jobLensId, Long defectCodeId, Long responsibleStageId, String description, Long workerEmployeeId) {
        // 1. Validate
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);
        Employee worker = employeeRepository.findById(workerEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);
        DefectCode defectCode = defectCodeRepository.findById(defectCodeId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionStage responsibleStage = productionStageRepository.findById(responsibleStageId)
                .orElseThrow(ResourceNotFoundException::new);

        // 2. Execute
        lens.setLensStatus(responsibleStage.getStageNo() > 2 ? LensStatus.FAIL_2 : LensStatus.FAIL_1);
        jobLensRepository.save(lens);

        ProductionJob job = lens.getProductionJob();
        List<StageExecution> runs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        stopJobAndInProcessStages(job, runs, "Worker defect: " + defectCode.getName());

        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
        return defectReportRepository.save(DefectReport.builder()
                .productionJob(job)
                .eye(eye)
                .source(DefectSource.WORKER)
                .defectCode(defectCode)
                .responsibleStage(responsibleStage)
                .responsibleWorker(worker)
                .description(description)
                .reportedBy(worker)
                .build());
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

    private QcInspection recordPass(
            JobLens lens, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl,
            Integer axis, String remarks, Employee inspector) {
        QcInspection saved = qcInspectionRepository.save(QcInspection.builder()
                .jobLens(lens)
                .checkpoint(checkpoint)
                .result(QcResult.PASS)
                .measuredSph(sph)
                .measuredCyl(cyl)
                .measuredAxis(axis)
                .remarks(remarks)
                .inspectedBy(inspector)
                .build());

        lens.setLensStatus(checkpoint == QcCheckpoint.QC1 ? LensStatus.PASS_1 : LensStatus.PASS_2);
        jobLensRepository.save(lens);
        return saved;
    }

    private void requireQcGateReady(JobLens lens, QcCheckpoint checkpoint, List<StageExecution> runs) {
        if (checkpoint == QcCheckpoint.QC1) {
            if (!QcGatePolicy.surfaceFinished(runs, QcGatePolicy.sideOf(lens))) {
                throw new AppException(ErrorCode.SURFACE_NOT_FINISHED);
            }
            return;
        }
        if (checkpoint == QcCheckpoint.QC2) {
            List<StageExecution> route = StageExecutionPolicy.currentRows(runs, QcGatePolicy.sideOf(lens));
            Integer gate = QcGatePolicy.qc2GateStageNo(route);
            boolean gateFinished = false;
            boolean printingStarted = false;
            for (StageExecution exec : route) {
                int stageNo = QcGatePolicy.stageNoOf(exec);
                if (gate != null && stageNo == gate && exec.getStatus() == StageExecutionStatus.FINISHED) {
                    gateFinished = true;
                }
                if (stageNo == QcGatePolicy.PRINTING_PACKING_STAGE_NO && exec.getStatus() != StageExecutionStatus.NOT_STARTED) {
                    printingStarted = true;
                }
            }
            if (lens.getLensStatus() != LensStatus.WAITING_QC2 || !gateFinished || printingStarted) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính phải phủ xong (công đoạn trước In & Đóng gói) và đang chờ QC2");
            }
        }
    }

    private void stopJobAndInProcessStages(ProductionJob job, List<StageExecution> runs, String stopReason) {
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);
        for (StageExecution exec : runs) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                exec.setStatus(StageExecutionStatus.STOPPED);
                exec.setStopReason(stopReason);
                stageExecutionRepository.save(exec);
            }
        }
    }

    private Map<String, QcJobPassRequest.QcEyeReadingRequest> indexEyeReadings(QcJobPassRequest request) {
        Map<String, QcJobPassRequest.QcEyeReadingRequest> readingsByEye = new HashMap<>();
        if (request == null || request.getEyes() == null) {
            return readingsByEye;
        }
        for (QcJobPassRequest.QcEyeReadingRequest item : request.getEyes()) {
            if (item != null && item.getEye() != null && !item.getEye().isBlank()) {
                readingsByEye.put(item.getEye().trim().toUpperCase(), item);
            }
        }
        return readingsByEye;
    }
}
