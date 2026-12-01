package vn.ipoms.mapper.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface AdditionalServiceMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "serviceGroup", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    AdditionalService toEntity(SaveAdditionalServiceRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "serviceGroup", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(SaveAdditionalServiceRequest request, @MappingTarget AdditionalService service);

    @Mapping(target = "serviceGroupId", source = "serviceGroup.id")
    @Mapping(target = "serviceGroupName", source = "serviceGroup.name")
    @Mapping(target = "rules", ignore = true)
    AdditionalServiceResponse toResponse(AdditionalService service);
}
