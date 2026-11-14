package vn.ipoms.mapper.dealer;

import org.mapstruct.Mapper;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class)
public interface DealerMapper {

    DealerResponse toResponse(Dealer dealer);

    BranchResponse toBranchResponse(Branch branch);
}
