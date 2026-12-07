package vn.ipoms.service.warranty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.warranty.WarrantyTicketFilter;
import vn.ipoms.dto.response.warranty.WarrantyTicketDetailResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRowResponse;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.util.List;

public interface WarrantyTicketService {

    /**
     * Create warranty ticket for delivered order (auto on delivery or manual) (UC-CS-04).
     */
    WarrantyTicket createWarrantyTicket(Long rxOrderId, WarrantyTicketSource source, Long createdByUserId);

    /**
     * UC-CS-03 Step 10.2: a warranty remake has been delivered (the order became Success Delivery). Closes the linked
     * warranty request(s): for a "-BH" order the request it was created for, for an original order the requests whose
     * remake is produced on it (In production). Runs in the caller's transaction. Returns the requests closed.
     */
    List<WarrantyRequest> closeRequestsForDeliveredRemake(Long rxOrderId);

    /** Creates a manual warranty ticket for an eligible original order (UC-CS-04). */
    WarrantyTicket createManualWarrantyTicket(Long rxOrderId, Long csUserId);

    WarrantyTicketResponse createManualWarrantyTicket(Long orderId);

    /**
     * Query warranty tickets with paging and filters (UC-CS-05).
     */
    Page<WarrantyTicketRowResponse> searchTickets(
            WarrantyTicketFilter filter, Pageable pageable);

    /**
     * Get warranty ticket details by ID.
     */
    WarrantyTicketDetailResponse getTicketDetail(Long ticketId);

    WarrantyTicketDetailResponse getTicketDetailByOrderId(Long orderId);

    /** Soft-deletes a warranty ticket without linked requests (UC-CS-07). */
    void deleteTicket(Long ticketId, Long csUserId, String reason);

    /** Soft-deletes a warranty ticket for the currently signed-in CS user (UC-CS-07). */
    void deleteTicket(Long ticketId, String reason);
}
