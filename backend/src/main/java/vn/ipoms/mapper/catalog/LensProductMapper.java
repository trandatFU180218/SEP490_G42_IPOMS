package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface LensProductMapper {

    @Mapping(target = "brandId", source = "brand.id")
    @Mapping(target = "brandName", source = "brand.name")
    @Mapping(target = "lensTypeId", source = "lensType.id")
    @Mapping(target = "lensTypeName", source = "lensType.name")
    @Mapping(target = "lensDesignId", source = "lensDesign.id")
    @Mapping(target = "lensDesignName", source = "lensDesign.name")
    @Mapping(target = "visionZoneId", source = "visionZone.id")
    @Mapping(target = "visionZoneName", source = "visionZone.name")
    @Mapping(target = "refractiveIndexId", source = "refractiveIndex.id")
    @Mapping(target = "refractiveIndexName", source = "refractiveIndex.name")
    @Mapping(target = "lensMaterialId", source = "lensMaterial.id")
    @Mapping(target = "lensMaterialName", source = "lensMaterial.name")
    @Mapping(target = "coatingId", source = "coating.id")
    @Mapping(target = "coatingName", source = "coating.name")
    @Mapping(target = "lensColorId", source = "lensColor.id")
    @Mapping(target = "lensColorName", source = "lensColor.name")
    @Mapping(target = "colorFeatureId", source = "colorFeature.id")
    @Mapping(target = "colorFeatureName", source = "colorFeature.name")
    LensProductResponse toResponse(LensProduct lens);
}
