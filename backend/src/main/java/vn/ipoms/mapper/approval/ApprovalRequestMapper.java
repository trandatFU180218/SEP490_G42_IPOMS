package vn.ipoms.mapper.approval;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.approval.ApprovalRequestListItemResponse;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface ApprovalRequestMapper {

    @Mapping(target = "type", source = "requestType")
    @Mapping(target = "requestedDiscount", source = "requestedValue")
    ApprovalRequestListItemResponse toListItem(ApprovalRequest request);
}
