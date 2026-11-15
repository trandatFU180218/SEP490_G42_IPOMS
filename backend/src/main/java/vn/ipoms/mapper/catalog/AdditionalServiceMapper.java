package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface AdditionalServiceMapper {

    @Mapping(target = "serviceGroupId", source = "serviceGroup.id")
    @Mapping(target = "serviceGroupName", source = "serviceGroup.name")
    AdditionalServiceResponse toResponse(AdditionalService service);
}
