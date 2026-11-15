package vn.ipoms.service.warranty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.warranty.WarrantyTicket;

public interface WarrantyTicketService {

    /**
     * Create warranty ticket for delivered order (auto on delivery or manual) (UC-CS-04).
     */
    WarrantyTicket createWarrantyTicket(Long rxOrderId, WarrantyTicketSource source, Long createdByUserId);

    /**
     * Query warranty tickets with paging and filters (UC-CS-05).
     */
    Page<WarrantyTicket> searchTickets(Specification<WarrantyTicket> spec, Pageable pageable);

    /**
     * Get warranty ticket details by ID.
     */
    WarrantyTicket getTicketDetail(Long ticketId);

    /**
     * Delete or cancel warranty ticket created by mistake (UC-CS-07).
     */
    void cancelTicket(Long ticketId, Long csUserId);
}
