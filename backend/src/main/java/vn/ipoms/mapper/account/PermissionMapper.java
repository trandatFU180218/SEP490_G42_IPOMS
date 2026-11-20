package vn.ipoms.mapper.account;

import org.mapstruct.Mapper;
import vn.ipoms.dto.response.account.PermissionResponse;
import vn.ipoms.entity.account.Permission;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface PermissionMapper {

    PermissionResponse toResponse(Permission permission);
}
