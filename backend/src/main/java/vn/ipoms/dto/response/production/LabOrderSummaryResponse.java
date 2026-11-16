package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabOrderSummaryResponse {

    private Long id;
    private String orderCode;
    private String status;
    private String customerName;
    private String priority;
    private LocalDate dueDate;
    private Integer itemCount;
    private boolean onHold;
    private LocalDate expectedBlankDate;
    private String waitingBlankNote;
    private Object cannotProduce;
    private String changeRequestState;
    private Object cancellation;
}
