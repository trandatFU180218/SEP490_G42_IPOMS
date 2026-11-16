package vn.ipoms.dto.response.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.ipoms.dto.response.production.JobStageResponse;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StageStatisticsRow {
    private JobStageResponse stage;
    private int output;
    private int ngQty;
}
