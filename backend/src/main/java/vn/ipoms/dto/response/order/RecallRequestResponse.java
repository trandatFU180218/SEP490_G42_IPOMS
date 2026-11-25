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
    private Long orderId;
    private RecallRequestStatus status;
    private String reason;
    private Long requestedById;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private Long decidedById;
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
                .orderId(request.getRxOrder() != null ? request.getRxOrder().getId() : null)
                .status(request.getStatus())
                .reason(request.getReason())
                .requestedById(request.getRequestedBy() != null ? request.getRequestedBy().getId() : null)
                .requestedAt(request.getRequestedAt())
                .requestedByName(requestedByName)
                .decidedById(request.getDecidedBy() != null ? request.getDecidedBy().getId() : null)
                .decidedAt(request.getDecidedAt())
                .decidedByName(decidedByName)
                .decisionNote(request.getDecisionNote())
                .build();
    }
}
