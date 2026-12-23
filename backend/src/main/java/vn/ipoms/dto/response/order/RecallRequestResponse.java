package vn.ipoms.dto.response.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.RecallRequest;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecallRequestResponse {

    private Long id;
    private RecallRequestStatus status;
    private String reason;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private String decidedByName;
    private String decisionNote;
    private LocalDateTime decidedAt;

    public static RecallRequestResponse from(RecallRequest request) {
        if (request == null) return null;
        return from(request,
                request.getRequestedBy() == null ? null : request.getRequestedBy().getUsername(),
                request.getDecidedBy() == null ? null : request.getDecidedBy().getUsername());
    }

    public static RecallRequestResponse from(
            RecallRequest request, String requestedByName, String decidedByName) {
        if (request == null) return null;
        return RecallRequestResponse.builder()
                .id(request.getId())
                .status(request.getStatus())
                .reason(request.getReason())
                .requestedAt(request.getRequestedAt())
                .requestedByName(requestedByName)
                .decidedAt(request.getDecidedAt())
                .decidedByName(decidedByName)
                .decisionNote(request.getDecisionNote())
                .build();
    }
}
