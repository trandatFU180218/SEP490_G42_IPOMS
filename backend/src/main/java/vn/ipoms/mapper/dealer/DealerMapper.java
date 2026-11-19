package vn.ipoms.mapper.dealer;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface DealerMapper {

    /** Sales in charge is not a dealer column; GET /dealers/me fills it from sales_assignment. */
    @Mapping(target = "salesEmployeeCode", ignore = true)
    @Mapping(target = "salesName", ignore = true)
    @Mapping(target = "branchCount", ignore = true)
    @Mapping(target = "creditUsed", ignore = true)
    DealerResponse toResponse(Dealer dealer);

    BranchResponse toBranchResponse(Branch branch);

    @Mapping(target = "branchName", source = "name")
    @Mapping(target = "deliveryAddress", source = "address")
    @Mapping(target = "loginUsername", source = "user.username")
    BranchListItemResponse toBranchListItemResponse(Branch branch);
}
