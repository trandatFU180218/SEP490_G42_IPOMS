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
import vn.ipoms.entity.enums.WarrantyResult;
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

    WarrantyRequestResponse markOldLensSentBack(Long requestId);

    WarrantyRequestResponse markOldLensReceived(Long requestId);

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
    WarrantyRequest qcInspectClaim(Long requestId, String qcConclusion, String faultAttribution, boolean agreedWithLabLeader, WarrantyResult result, Long qcEmployeeId);

    default WarrantyRequest qcInspectClaim(Long requestId, String qcConclusion, String faultAttribution, boolean agreedWithLabLeader, WarrantyResult result, Long qcEmployeeId, String rejectReason) {
        return qcInspectClaim(requestId, qcConclusion, faultAttribution, agreedWithLabLeader, result, qcEmployeeId);
    }

    /**
     * Lab Leader approves warranty remake and triggers a WARRANTY_REMAKE job (UC-LL-12).
     */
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
