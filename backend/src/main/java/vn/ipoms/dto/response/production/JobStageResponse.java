package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStageResponse {

    private Long id;
    private String stageCode;
    private String stageName;
    /** Position of the stage in this JOB's route (1, 2, …); a route without AR Coat has Printing & Packing at 4. */
    private Integer seqNo;
    /** Fixed production_stage.stage_no (1–5): the number shown on screens (user 27/11). */
    private Integer stageNo;
}
