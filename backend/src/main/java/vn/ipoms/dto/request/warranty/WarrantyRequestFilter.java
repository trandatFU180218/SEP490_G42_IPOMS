package vn.ipoms.dto.request.warranty;

import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.WarrantyResult;

@Getter
@Setter
public class WarrantyRequestFilter {

    private String requestStatus;
    private String processingStatus;
    private WarrantyResult warrantyResult;
    private Boolean released;
    private Boolean productionReady;
    private Long orderId;
    private Long ticketId;
    private String keyword;
}
