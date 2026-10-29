package vn.ipoms.mapper.order;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface RxOrderMapper {

    /** lensNames comes from a separate item query and is set by the service. */
    @Mapping(target = "dealerId", source = "dealer.id")
    @Mapping(target = "dealerCode", source = "dealer.dealerCode")
    @Mapping(target = "dealerName", source = "dealer.dealerName")
    @Mapping(target = "branchId", source = "branch.id")
    @Mapping(target = "branchName", source = "branch.nameBranch")
    @Mapping(target = "statusId", source = "orderStatus.id")
    @Mapping(target = "statusName", source = "orderStatus.nameStatus")
    @Mapping(target = "salesId", source = "employee.id")
    @Mapping(target = "salesName", source = "employee.fullName")
    @Mapping(target = "lensNames", ignore = true)
    RxOrderSummaryResponse toSummaryResponse(RxOrder order);
}
