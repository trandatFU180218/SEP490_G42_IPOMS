package vn.ipoms.dto.response.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerStatisticsResponse {
    private String from;
    private String to;
    private int totalOutput;
    private int totalNg;
    private int totalAttributedDefects;
    private Double avgMinutesPerLens;
    private List<StageStatisticsRow> stages;
    private List<WorkerStatisticsRow> workers;
}
