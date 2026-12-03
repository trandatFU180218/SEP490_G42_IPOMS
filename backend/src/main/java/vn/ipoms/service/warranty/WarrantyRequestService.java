package vn.ipoms.service.warranty;

import org.springframework.core.io.Resource;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.dto.request.warranty.DeclineChargeableWarrantyRequest;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyRequest;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.dto.request.warranty.UpdateWarrantyRequest;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;

public interface WarrantyRequestService {

    WarrantyRequestResponse declineChargeableWarranty(
            Long requestId, DeclineChargeableWarrantyRequest input);

    /** Submits a warranty request with evidence files for the signed-in requester. */
    WarrantyRequestResponse submitClaim(CreateWarrantyRequest request, List<MultipartFile> files);

    SubmitRxOrderResponse createWarrantyOrder(
            Long warrantyRequestId, CreateWarrantyOrderRequest request);

    WarrantyRequestResponse viewRequest(Long id);

    WarrantyRequestResponse updateRequest(
            Long requestId, UpdateWarrantyRequest request, List<MultipartFile> files);

    /** UC-CS-06 step 7.3; {@code version} null skips the stale-data check (clients without a body). */
    WarrantyRequestResponse markOldLensSentBack(Long requestId, Integer version);

    /** UC-CS-06 step 7.1: also records the CS user and the time; {@code version} as above. */
    WarrantyRequestResponse markOldLensReceived(Long requestId, Integer version);

    WarrantyRequestResponse requestPhysicalLens(Long requestId, String reason);

    WarrantyRequestResponse cancelOwnRequest(Long id);

    EvidenceFile loadEvidence(Long requestId, Long attachmentId);

    record EvidenceFile(Resource content, String name, String mediaType) { }

    /**
     * CS accepts warranty claim for factory technical inspection (UC-CS-11).
     */
    WarrantyRequest csAcceptClaim(Long requestId, Long csUserId);

    /**
     * CS rejects warranty claim with a reason (UC-CS-11).
     */
    WarrantyRequest csRejectClaim(Long requestId, String rejectReason, Long csUserId);

    /**
     * QC technician inspects returned lens at lab and attributes fault (UC-QC-05).
     */
    WarrantyRequestResponse qcInspectClaim(Long requestId, QcInspectClaimRequest request);

    /**
     * Lab Leader: free "-BH" order of an APPROVED_FREE request without a live one (UC-LL-12, unified flow
     * 03/12/2026). Idempotent: returns the request with the order it already has.
     */
    WarrantyRequestResponse createFreeWarrantyOrder(Long requestId);

    /**
     * Old flow: warranty remake on the original order (UC-LL-12, REUSE_ORIGINAL).
     * @deprecated replaced by the "-BH" order flow; kept until the requests released this way are
     * closed and the business confirms dropping the 1-month rule. // PENDING(A3, B6)
     */
    @Deprecated
    ProductionJob approveWarrantyRemake(Long requestId, String newJobNo, Long labLeaderUserId);

    /**
     * Query warranty claims with filters and pagination.
     */
    Page<WarrantyRequestResponse> searchRequests(
            Specification<WarrantyRequest> spec,
            Pageable pageable);

    /**
     * Get warranty request detail with order and inspection attributes.
     */
    WarrantyRequest getRequestDetail(Long requestId);
}
