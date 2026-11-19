package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface TechnicalLimitMapper {

    @Mapping(target = "lensTypeId", source = "lensType.id")
    @Mapping(target = "refractiveIndexId", source = "refractiveIndex.id")
    @Mapping(target = "lensDesignId", source = "lensDesign.id")
    TechnicalLimitResponse toResponse(TechnicalLimit technicalLimit);
}
