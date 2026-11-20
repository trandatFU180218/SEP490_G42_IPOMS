package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import vn.ipoms.dto.request.catalog.SaveLensProductRequest;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface LensProductMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "brand", ignore = true)
    @Mapping(target = "lensType", ignore = true)
    @Mapping(target = "lensDesign", ignore = true)
    @Mapping(target = "visionZone", ignore = true)
    @Mapping(target = "refractiveIndex", ignore = true)
    @Mapping(target = "lensMaterial", ignore = true)
    @Mapping(target = "coating", ignore = true)
    @Mapping(target = "lensColor", ignore = true)
    @Mapping(target = "colorFeature", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "catalogImport", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    LensProduct toEntity(SaveLensProductRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "brand", ignore = true)
    @Mapping(target = "lensType", ignore = true)
    @Mapping(target = "lensDesign", ignore = true)
    @Mapping(target = "visionZone", ignore = true)
    @Mapping(target = "refractiveIndex", ignore = true)
    @Mapping(target = "lensMaterial", ignore = true)
    @Mapping(target = "coating", ignore = true)
    @Mapping(target = "lensColor", ignore = true)
    @Mapping(target = "colorFeature", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "catalogImport", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(SaveLensProductRequest request, @MappingTarget LensProduct product);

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
    @Mapping(target = "unavailabilityReason", expression = "java(lens.getStatus() == vn.ipoms.entity.enums.LensProductStatus.HIDDEN ? \"MISSING_PRICE\" : null)")
    @Mapping(target = "availability", ignore = true)
    @Mapping(target = "unavailableReasons", ignore = true)
    @Mapping(target = "priceListVersion", ignore = true)
    @Mapping(target = "blankCount", ignore = true)
    LensProductResponse toResponse(LensProduct lens);
}
