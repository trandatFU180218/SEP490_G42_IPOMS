package vn.ipoms.service.dealer;

import java.util.List;
import java.util.Optional;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;

public interface DealerService {

    /** Throws RESOURCE_NOT_FOUND when the dealer does not exist. */
    Dealer getDealer(Long dealerId);

    /** Throws RESOURCE_NOT_FOUND when the branch does not exist or belongs to another dealer. */
    Branch getBranchOfDealer(Long branchId, Long dealerId);

    /** Dealers currently assigned to the Sales who owns this login account. */
    List<Long> getAssignedDealerIds(Long userId);

    boolean isAssignedToSales(Long userId, Long dealerId);

    /** The Sales currently in charge of the dealer, if any. */
    Optional<Employee> findSalesInCharge(Long dealerId);
}
