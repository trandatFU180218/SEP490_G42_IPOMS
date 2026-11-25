package vn.ipoms.dto.response.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.order.CannotProduceReport;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CannotProduceReportResponse {

    private Long id;
    private Long orderId;
    private Long orderItemId;
    private Long reasonCategoryId;
    private String reasonCategoryName;
    private String explanation;
    private String suggestion;
    private Long createdById;
    private String createdByName;
    private LocalDateTime createdAt;

    public static CannotProduceReportResponse from(CannotProduceReport report) {
        return from(report, null);
    }

    public static CannotProduceReportResponse from(
            CannotProduceReport report, String createdByName) {
        if (report == null) return null;
        return CannotProduceReportResponse.builder()
                .id(report.getId())
                .orderId(report.getRxOrder() != null ? report.getRxOrder().getId() : null)
                .orderItemId(report.getOrderItem() != null ? report.getOrderItem().getId() : null)
                .reasonCategoryId(report.getReasonCategory() != null ? report.getReasonCategory().getId() : null)
                .reasonCategoryName(report.getReasonCategory() != null ? report.getReasonCategory().getName() : null)
                .explanation(report.getExplanation())
                .suggestion(report.getSuggestion())
                .createdById(report.getCreatedBy())
                .createdByName(createdByName)
                .createdAt(report.getCreatedAt())
                .build();
    }
}
