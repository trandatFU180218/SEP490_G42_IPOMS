package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessLogResponse {

    private Long id;
    private Long jobId;
    private String jobNumber;
    private String orderCode;
    private JobStageResponse stage;
    /** Eye scope of the run: R, L or BOTH (a one-eye Rework run is R or L). */
    private String eye;
    private JobOwnerResponse worker;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long durationMinutes;
    private Integer standardMinutes;
    private String machine;
    private Integer okQty;
    private Integer ngQty;
    private boolean fastFlag;
    private boolean isRework;
    private String status;
    private String stopReason;
}
