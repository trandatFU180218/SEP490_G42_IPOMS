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
public class ProductionSetupItemDraftRequest {

    private Long itemId;
    private String jobNumber;
    private Long blankId;
    private Double base;
    private String baseChangeReason;
    private Double dia;
    private Boolean diaSpecial;
    private String diaReason;
    private List<Long> stageIds;
}
