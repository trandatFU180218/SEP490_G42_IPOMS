package vn.ipoms.mapper.account;

import java.util.Map;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.account.SystemParameterResponse;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface SystemParameterMapper {

    @Mapping(target = "key", source = "paramKey")
    @Mapping(target = "value", source = "paramValue")
    @Mapping(target = "updatedByUser", ignore = true)
    SystemParameterResponse toResponse(SystemParameter parameter);

    /** usernames: user id -> username, loaded once for every parameter in the response. */
    default SystemParameterResponse toResponse(SystemParameter parameter, Map<Long, String> usernames) {
        SystemParameterResponse r = toResponse(parameter);
        Long userId = parameter.getUpdatedBy();
        SystemParameterResponse.UserRef user = userId == null || !usernames.containsKey(userId) ? null
                : new SystemParameterResponse.UserRef(userId, usernames.get(userId));
        return new SystemParameterResponse(r.id(), r.key(), r.value(), r.valueType(), r.minValue(), r.maxValue(),
                r.unit(), r.description(), r.updatedBy(), r.updatedAt(), r.version(), user);
    }
}
