package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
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
    private LocalDate expectedBlankDate;
    private String waitingBlankNote;
    private Object cannotProduce;
    private Object changeRequest;
    private List<ProductionSetupItemResponse> items;
    private Object draft;
}
