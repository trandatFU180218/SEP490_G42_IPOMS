package vn.ipoms.dto.response.warranty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarrantyTicketResponse {

    private Long id;
    private Long rxOrderId;
    private String ticketCode;
    private WarrantyTicketSource source;
    private Long createdById;
    private LocalDateTime createdAt;

    public static WarrantyTicketResponse from(WarrantyTicket ticket) {
        if (ticket == null) return null;
        return WarrantyTicketResponse.builder()
                .id(ticket.getId())
                .rxOrderId(ticket.getRxOrder() != null ? ticket.getRxOrder().getId() : null)
                .ticketCode(ticket.getTicketCode())
                .source(ticket.getSource())
                .createdById(ticket.getCreatedBy())
                .createdAt(ticket.getCreatedAt())
                .build();
    }
}
