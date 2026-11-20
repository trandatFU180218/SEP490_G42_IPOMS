package vn.ipoms.mapper.account;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.account.SystemParameterResponse;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface SystemParameterMapper {

    @Mapping(target = "key", source = "paramKey")
    @Mapping(target = "value", source = "paramValue")
    SystemParameterResponse toResponse(SystemParameter parameter);
}
