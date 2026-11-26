package vn.ipoms.service.dealer;

import java.util.List;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.CreateBranchRequest;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerDetailResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest;
import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.dto.request.dealer.ReassignSalesRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;

public interface DealerService {

    /**
     * Dealer search of the order form (code, name, tax code, phone). A Sales only finds the
     * dealers currently assigned to them; factory staff find every dealer.
     */
    PageResponse<DealerResponse> getDealers(DealerFilter filter, Pageable pageable);

    /** Returns the detail of a dealer currently assigned to the signed-in Sales user. */
    DealerDetailResponse getDealerDetail(Long dealerId);

    /** Requires the signed-in Sales user to be currently assigned to the dealer. */
    void requireAssignedDealer(Long dealerId);

    /** Locks an active dealer assigned to the signed-in Sales user. */
    Dealer requireActiveAssignedDealerForUpdate(Long dealerId);

    /** Creates a dealer and its head-office login account for the signed-in Sales user. */
    CreatedAccountResponse<DealerCreatedResponse> createDealer(CreateDealerRequest request);

    CreatedAccountResponse<DealerCreatedResponse> issueDealerTemporaryPassword(Long dealerId);

    CreatedAccountResponse<BranchListItemResponse> issueBranchTemporaryPassword(Long branchId);

    /** Creates a branch and its login account for a dealer assigned to the signed-in Sales user. */
    CreatedAccountResponse<BranchListItemResponse> createBranch(CreateBranchRequest request);

    /** Returns the configured defaults for the Sales dealer creation form. */
    DealerCreationDefaultsResponse getCreationDefaults();

    /**
     * ACTIVE branches of a dealer in the caller's scope; a branch account only gets its own
     * branch. A dealer outside the scope is reported as not found.
     */
    List<BranchResponse> getBranches(Long dealerId);

    /** Paginated branch list for a dealer head office or for Sales viewing an assigned dealer. */
    PageResponse<BranchListItemResponse> getBranchPage(BranchFilter filter, Pageable pageable);

    /** Branch information within the signed-in head-office account's dealer. */
    BranchListItemResponse getBranchDetail(Long branchId);

    /** Summarizes submitted RX orders for a branch owned by the signed-in head office. */
    BranchOrderSummaryResponse getBranchOrderSummary(Long branchId);

    /** Dealer of the signed-in dealer or branch account, found by its user id. */
    DealerResponse getMyDealer();

    DealerResponse verifyDealerCode(Long id, VerifyDealerCodeRequest request);

    DealerResponse getDealer(Long id);

    DealerResponse getDealerByCode(String dealerCode);

    CreditStatusResponse getCreditStatus(Long id);

    DealerResponse updateCreditTerms(Long id, UpdateCreditTermsRequest request);

    DealerResponse reassignSales(Long id, ReassignSalesRequest request);
}
