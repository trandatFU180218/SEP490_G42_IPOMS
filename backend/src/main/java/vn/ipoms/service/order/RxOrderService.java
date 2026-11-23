package vn.ipoms.service.order;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;

/** RX order use cases (UC-DE-01, UC-DE-04). */
public interface RxOrderService {

    /** Delivered and eligible open order totals for dealers in the caller's verified scope. */
    Map<Long, BigDecimal> getDealerCreditUsedByIds(Collection<Long> dealerIds);

    /** Summarizes submitted RX orders for a branch within the verified dealer scope. */
    BranchOrderSummaryResponse getBranchOrderSummary(Long dealerId, Long branchId);

    /**
     * Saves and submits a new order in one transaction: prices and the technical limit
     * (calculateTotal), the discount check, the credit check, then the order code. The order is
     * always PENDING; holdDiscount / holdCredit tell whether it still waits for an approval
     * (GBR-CM-20). Nothing is saved when a confirmation is still required (422).
     */
    SubmitRxOrderResponse submit(SubmitRxOrderRequest request, List<MultipartFile> photos);

    /**
     * Saves a new draft (GBR-18): no order code, no credit reserved, no technical-limit,
     * discount or credit check. Lines are optional; when present they are priced like at submit.
     */
    SubmitRxOrderResponse createDraft(SaveRxOrderRequest request);

    /** Replaces the whole content of a draft; only its creator, only while it is DRAFT. */
    SubmitRxOrderResponse updateDraft(Long id, SaveRxOrderRequest request);

    /**
     * Replaces the content of a draft with the request and submits it, with the same checks
     * as {@link #submit}. Nothing is changed when a confirmation is still required (422).
     */
    SubmitRxOrderResponse submitDraft(Long id, SubmitRxOrderRequest request);

    /** Corrects and resubmits a returned order while preserving its original identity. */
    RxOrderResponse resubmitReturnedOrder(Long id, ResubmitRxOrderRequest request);

    /** Soft-deletes a draft (is_deleted); only its creator, only while it is DRAFT. */
    void deleteDraft(Long id);

    /**
     * Adds product photos to a draft (UC-DE-01); only its creator, only while it is DRAFT.
     * Images only, each at most 10 MB (spring.servlet.multipart).
     */
    List<OrderPhotoResponse> addPhotos(Long id, List<MultipartFile> files);

    /** Removes one photo of a draft, row and file; only its creator, only while it is DRAFT. */
    void deletePhoto(Long id, Long photoId);

    /** File of one photo; the order must be visible to the caller as in getOrder (404 otherwise). */
    OrderPhotoFile getPhoto(Long id, Long photoId);

    /**
     * Lists the orders within the caller's data scope (GBR-CM-23): a Branch account sees its own
     * branch, a Head Office account every branch of its dealer, a Sales the orders whose Sales in
     * charge is them, factory staff every order. Drafts only to their creator. A dealerId /
     * branchId outside the scope is rejected with 403 (MSG-CM-23). Price fields follow the
     * caller's role (GBR-CM-08).
     */
    PageResponse<RxOrderSummaryResponse> searchOrders(RxOrderFilter filter, Pageable pageable);

    /**
     * Order detail (UC-DE-02): header, lens lines with lens attributes, RX data of each eye and
     * additional services. Out of the caller's data scope, a draft of someone else or deleted:
     * 404 (MSG-CM-24). Price fields follow the caller's role (GBR-CM-08, GBR-CM-25).
     * Deliveries and recall requests are served by their own endpoints.
     */
    RxOrderResponse getOrder(Long id);

    /** Receives a pending RX order into the Lab Leader's review queue. */
    RxOrderResponse receiveOrder(Long orderId);

    /** Returns a pending RX order to its entrant for clarification. */
    RxOrderResponse returnOrder(Long orderId, String reason);

    /** Requests recall of a submitted RX order within the caller's data scope. */
    RecallRequestResponse requestRecall(Long orderId, String reason);

    RecallRequestResponse decideRecallRequest(Long recallRequestId, DecideRecallRequest request);
}
