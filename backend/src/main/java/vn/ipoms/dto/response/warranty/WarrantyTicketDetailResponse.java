package vn.ipoms.dto.response.warranty;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record WarrantyTicketDetailResponse(
        @JsonUnwrapped WarrantyTicketRowResponse ticket,
        List<WarrantyTicketItemResponse> items,
        List<WarrantyTicketRequestRowResponse> requests) {
}
