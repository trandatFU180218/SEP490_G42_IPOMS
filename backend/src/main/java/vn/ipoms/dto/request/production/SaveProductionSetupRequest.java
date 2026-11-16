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
public class SaveProductionSetupRequest {

    private List<Long> stageIds;
    private List<ProductionSetupItemDraftRequest> items;
}
