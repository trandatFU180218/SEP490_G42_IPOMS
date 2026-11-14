package vn.ipoms.mapper.catalog;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.response.catalog.ServiceRuleResponse;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.ServiceRule;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.mapper.MapStructConfig;

/** Catalog data read by the order form (GET /catalog/...). */
@Mapper(config = MapStructConfig.class)
public interface CatalogMapper {

    @Mapping(target = "brandId", source = "brand.id")
    @Mapping(target = "brandName", source = "brand.name")
    @Mapping(target = "lensTypeId", source = "lensType.id")
    @Mapping(target = "lensTypeName", source = "lensType.name")
    @Mapping(target = "lensDesignId", source = "lensDesign.id")
    @Mapping(target = "lensDesignName", source = "lensDesign.name")
    @Mapping(target = "refractiveIndexId", source = "refractiveIndex.id")
    @Mapping(target = "refractiveIndexName", source = "refractiveIndex.name")
    @Mapping(target = "refractiveIndexValue", source = "refractiveIndex.indexValue")
    @Mapping(target = "coatingId", source = "coating.id")
    @Mapping(target = "coatingName", source = "coating.name")
    @Mapping(target = "colorFeatureId", source = "colorFeature.id")
    @Mapping(target = "colorFeatureName", source = "colorFeature.name")
    LensProductResponse toLensProductResponse(LensProduct lens);

    @Mapping(target = "lensTypeId", source = "lensType.id")
    @Mapping(target = "refractiveIndexId", source = "refractiveIndex.id")
    @Mapping(target = "lensDesignId", source = "lensDesign.id")
    TechnicalLimitResponse toTechnicalLimitResponse(TechnicalLimit limit);

    @Mapping(target = "lensTypeId", source = "lensType.id")
    ServiceRuleResponse toServiceRuleResponse(ServiceRule rule);

    @Mapping(target = "id", source = "service.id")
    @Mapping(target = "name", source = "service.name")
    @Mapping(target = "serviceGroupId", source = "service.serviceGroup.id")
    @Mapping(target = "serviceGroupName", source = "service.serviceGroup.name")
    @Mapping(target = "retailPrice", source = "service.retailPrice")
    @Mapping(target = "priceUnit", source = "service.priceUnit")
    @Mapping(target = "mandatoryOverLimit", source = "service.mandatoryOverLimit")
    @Mapping(target = "rules", source = "rules")
    AdditionalServiceResponse toAdditionalServiceResponse(AdditionalService service,
                                                          List<ServiceRuleResponse> rules);
}
