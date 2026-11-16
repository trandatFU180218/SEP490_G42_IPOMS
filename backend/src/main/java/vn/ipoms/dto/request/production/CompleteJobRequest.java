package vn.ipoms.dto.request.production;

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
public class CompleteJobRequest {

    private Integer okQty;
    private Integer ngQty;
    private String machine;
    private String note;
}
