package vn.ipoms.dto.response.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;

@Builder
public record ProductionStatisticsResponse(
        Period period, Period comparison, boolean comparisonHasData,
        Totals totals, List<EmployeeRow> employees, List<QcInspectorRow> qcInspectors) {
    public record Period(LocalDate from, LocalDate to) { }
    /**
     * lenses = output (lenses) of FINISHED records at every stage = original + rework + remakes; ngQty, attributedDefects
     * and fastScans follow the same shared definitions as Worker Statistics (WorkerOutputRules). finishedLenses
     * (original + rework) is the base of the Accountant defect rate.
     */
    public record Figures(long lenses, long batches, long original, long rework, long remakes, long qcInspected,
                          long qcPassedFirst, long actualMinutes, long standardMinutes,
                          long fastScans, long ngQty, long attributedDefects, long finishedLenses, long produced) {
        public static Figures zero() { return new Figures(0,0,0,0,0,0,0,0,0,0,0,0,0,0); }
    }
    public record Totals(Figures current, Figures previous) { }
    public record StageRef(Long id, String stageCode, String stageName, Integer seqNo) { }
    public record StageRow(StageRef stage, String unit, Figures current, Figures previous) { }
    public record EmployeeRow(Long employeeId, String employeeCode, String name,
                              Figures current, Figures previous, List<StageRow> stages) { }
    public record QcFigures(long qc1, long qc2, long passed, long failed) { }
    public record QcInspectorRow(Long employeeId, String employeeCode, String name,
                                 QcFigures current, QcFigures previous) { }
    public record SourceRow(Long id, String jobNo, String orderCode, StageRef stage,
                            String employeeName, LocalDateTime startedAt, LocalDateTime finishedAt,
                            int quantity, String batchCode, String qcResult, String status,
                            int ngQty, boolean remake, boolean fast, long actualMinutes,
                            Integer standardMinutes, String outputGroup) { }
}
