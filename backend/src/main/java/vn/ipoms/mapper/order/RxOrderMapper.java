package vn.ipoms.mapper.order;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.response.order.OrderAdditionalServiceResponse;
import vn.ipoms.dto.response.order.OrderItemResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderHasAdditionalService;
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

    /** warningCodes depend on the action just performed and are set by the service. */
    @Mapping(target = "statusId", source = "orderStatus.id")
    @Mapping(target = "statusName", source = "orderStatus.nameStatus")
    @Mapping(target = "dealerId", source = "dealer.id")
    @Mapping(target = "dealerCode", source = "dealer.dealerCode")
    @Mapping(target = "dealerName", source = "dealer.dealerName")
    @Mapping(target = "dealerTaxCode", source = "dealer.codeTax")
    @Mapping(target = "branchId", source = "branch.id")
    @Mapping(target = "branchName", source = "branch.nameBranch")
    @Mapping(target = "salesId", source = "employee.id")
    @Mapping(target = "salesName", source = "employee.fullName")
    @Mapping(target = "priorityId", source = "priorityOrder.id")
    @Mapping(target = "priorityName", source = "priorityOrder.priorityName")
    @Mapping(target = "warningCodes", ignore = true)
    RxOrderResponse toResponse(RxOrder order);

    @Mapping(target = "lensId", source = "lens.id")
    @Mapping(target = "lensName", source = "lens.nameDaisy")
    OrderItemResponse toItemResponse(OrderItem item);

    @Mapping(target = "additionalServiceId", source = "additionalService.id")
    @Mapping(target = "serviceCode", source = "additionalService.serviceCode")
    @Mapping(target = "serviceName", source = "additionalService.serviceName")
    OrderAdditionalServiceResponse toAdditionalServiceResponse(RxOrderHasAdditionalService service);

    /** An empty SPH means 0 and an empty quantity means 1 (GBR-13). */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "orderItem", ignore = true)
    @Mapping(target = "sph", source = "sph", defaultValue = "0.0")
    @Mapping(target = "quantity", source = "quantity", defaultValue = "1")
    OrderEye toEye(OrderEyeRequest request);
}
