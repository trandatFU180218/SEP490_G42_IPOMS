package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobResponse {

    private Long id;
    private String jobNumber;
    private Long orderId;
    private String orderCode;
    private String orderStatus;
    private Long itemId;
    private String lensName;
    private List<String> eyes;
    private Integer lensCount;
    private JobStageResponse stage;
    private String step;
    private String status;
    private String jobStatus;
    private String stageStatus;
    private String lensStatus;
    private List<JobLensResponse> lenses;
    private String qcGate;
    private JobOwnerResponse owner;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private boolean arCoated;
    private boolean hasPendingChangeRequest;
    private boolean hasOpenDefect;
}
