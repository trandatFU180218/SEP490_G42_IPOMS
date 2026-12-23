package vn.ipoms.mapper.dealer;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.DealerDetailResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface DealerMapper {

    /** Sales in charge is not a dealer column; GET /dealers/me fills it from sales_assignment. */
    @Mapping(target = "salesEmployeeCode", ignore = true)
    @Mapping(target = "salesName", ignore = true)
    @Mapping(target = "salesEmployeeId", ignore = true)
    @Mapping(target = "currentDebt", ignore = true)
    @Mapping(target = "openOrders", ignore = true)
    @Mapping(target = "creditUsed", ignore = true)
    @Mapping(target = "availableCredit", ignore = true)
    @Mapping(target = "prepayment", ignore = true)
    @Mapping(target = "pendingPayments", ignore = true)
    @Mapping(target = "overdueCount", ignore = true)
    @Mapping(target = "overdueAmount", ignore = true)
    @Mapping(target = "dueSoonCount", ignore = true)
    @Mapping(target = "dueSoonAmount", ignore = true)
    @Mapping(target = "creditStatus", ignore = true)
    @Mapping(target = "branchCount", ignore = true)
    @Mapping(target = "salesAssignments", ignore = true)
    @Mapping(target = "history", ignore = true)
    @Mapping(target = "debtNote", ignore = true)
    @Mapping(target = "discountNote", ignore = true)
    @Mapping(target = "businessLicenseUrl", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "releasedOrderCodes", ignore = true)
    @Mapping(target = "verifiedBy", source = "verifiedBy.username")
    DealerResponse toResponse(Dealer dealer);

    @Mapping(target = "dealerName", source = "dealer.name")
    @Mapping(target = "discountPercent", source = "dealer.defaultDiscountPct")
    @Mapping(target = "loginLocked", source = "loginLocked")
    @Mapping(target = "salesName", source = "salesName")
    @Mapping(target = "createdBy", source = "createdBy")
    DealerDetailResponse toDetailResponse(
            Dealer dealer, boolean loginLocked, String salesName, String createdBy);

    BranchResponse toBranchResponse(Branch branch);

    @Mapping(target = "branchName", source = "name")
    @Mapping(target = "deliveryAddress", source = "address")
    @Mapping(target = "loginUsername", source = "user.username")
    BranchListItemResponse toBranchListItemResponse(Branch branch);
}
