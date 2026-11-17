package vn.ipoms.dto.response.production;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Worker Packing view of an in-process order.
 * Mirrors frontend PackingOrderResponse in production.ts.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PackingOrderResponse {

    private Long id;
    private String orderCode;
    private String status;

    @JsonProperty("isUrgent")
    private boolean isUrgent;

    private LocalDate dueDate;
    private int jobCount;
    private int finishedJobCount;
    private boolean canMarkReady;
}
