package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;
import java.util.List;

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
public class BranchOrderSummaryResponse {

    private long totalOrders;
    private List<StatusCount> byStatus;
    private BigDecimal retailTotal;

    public record StatusCount(String status, long count) {
    }
}
