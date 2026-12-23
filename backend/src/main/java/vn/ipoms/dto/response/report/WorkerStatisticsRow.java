package vn.ipoms.dto.response.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerStatisticsRow {
    private Long employeeId;
    private String employeeCode;
    private String name;
    /** Output (lenses) = originalQty + reworkQty + remakeQty (WorkerOutputRules). */
    private int output;
    private int originalQty;
    private int reworkQty;
    private int remakeQty;
    private int ngQty;
    private int attributedDefects;
    private Double defectRate;
    private Double avgMinutesPerLens;
    private int fastFlagCount;
}
