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
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.quality.QcInspectionService;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QcInspectionServiceImpl implements QcInspectionService {

    private final QcInspectionRepository qcInspectionRepository;
    private final DefectReportRepository defectReportRepository;
    private final DefectGroupRepository defectGroupRepository;
    private final DefectCodeRepository defectCodeRepository;
    private final JobLensRepository jobLensRepository;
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

        Employee inspector = employeeRepository.findById(qcEmployeeId)
                .orElseThrow(ResourceNotFoundException::new);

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

        return saved;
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

        lens.setLensStatus(LensStatus.WAITING_DISPOSITION);
        jobLensRepository.save(lens);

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
