package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.dto.response.order.OrderPhotoResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionSetupResponse {

    private Long orderId;
    private String orderCode;
    private String status;
    private String customerName;
    private LocalDate dueDate;
    private String note;
    private String contactAddress;
    private List<OrderPhotoResponse> photos;
    private LocalDate expectedBlankDate;
    private String waitingBlankNote;
    private LabOrderSummaryResponse.CannotProduceInfo cannotProduce;
    private RecallInfoDto recall;
    private Object changeRequest;
    private List<ProductionSetupItemResponse> items;
    private Object draft;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecallInfoDto {
        private String status;
        private String reason;
        private String requestedBy;
        private LocalDateTime requestedAt;
    }
}
