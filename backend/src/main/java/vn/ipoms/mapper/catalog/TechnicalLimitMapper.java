package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import vn.ipoms.dto.request.catalog.SaveTechnicalLimitRequest;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface TechnicalLimitMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "lensType", ignore = true)
    @Mapping(target = "refractiveIndex", ignore = true)
    @Mapping(target = "lensDesign", ignore = true)
    @Mapping(target = "active", constant = "true")
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    TechnicalLimit toEntity(SaveTechnicalLimitRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "lensType", ignore = true)
    @Mapping(target = "refractiveIndex", ignore = true)
    @Mapping(target = "lensDesign", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(SaveTechnicalLimitRequest request, @MappingTarget TechnicalLimit limit);

    @Mapping(target = "lensTypeId", source = "lensType.id")
    @Mapping(target = "lensTypeCode", source = "lensType.code")
    @Mapping(target = "lensTypeName", source = "lensType.name")
    @Mapping(target = "refractiveIndexId", source = "refractiveIndex.id")
    @Mapping(target = "refractiveIndexName", source = "refractiveIndex.name")
    @Mapping(target = "lensDesignId", source = "lensDesign.id")
    @Mapping(target = "lensDesignName", source = "lensDesign.name")
    TechnicalLimitResponse toResponse(TechnicalLimit limit);
}
