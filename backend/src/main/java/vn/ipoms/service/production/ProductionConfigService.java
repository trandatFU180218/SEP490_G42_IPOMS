package vn.ipoms.service.production;

import java.util.List;

import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.production.SaveProductionStepRequest;
import vn.ipoms.dto.response.production.ProductionStageResponse;
import vn.ipoms.dto.response.production.ProductionStepResponse;

public interface ProductionConfigService {
    List<ProductionStageResponse> getStages();
    ProductionStepResponse addStep(Long stageId, SaveProductionStepRequest request);
    ProductionStepResponse updateStep(Long id, SaveProductionStepRequest request);
    ProductionStepResponse setActive(Long id, boolean active, VersionActionRequest request);
}
