package vn.ipoms.dto.request.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCompleteRequest {

    private List<Long> jobIds;
    private List<BatchCompleteItemRequest> items;
    private String machine;
    private String note;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchCompleteItemRequest {
        private Long jobId;
        private Integer okQty;
        private Integer ngQty;
    }
}
