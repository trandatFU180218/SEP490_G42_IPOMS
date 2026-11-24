package vn.ipoms.mapper.account;

import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import vn.ipoms.dto.request.account.SaveEmployeeRequest;
import vn.ipoms.dto.response.account.EmployeeResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface EmployeeMapper {
    @Mapping(target = "linkedUser", source = "user")
    EmployeeResponse toResponse(Employee employee, @Context boolean includeLinkedUser);

    default EmployeeResponse.LinkedUser toLinkedUser(User user, @Context boolean includeLinkedUser) {
        if (!includeLinkedUser || user == null || user.getDeletedAt() != null) return null;
        return new EmployeeResponse.LinkedUser(user.getId(), user.getUsername(), user.getStatus());
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "pinHash", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    Employee toEntity(SaveEmployeeRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "pinHash", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntity(SaveEmployeeRequest request, @MappingTarget Employee employee);
}
