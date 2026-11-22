package vn.ipoms.dto.response.warranty;

import vn.ipoms.entity.enums.EyeSide;

import java.util.List;

public record WarrantyTicketItemResponse(
        Long itemId,
        String itemLabel,
        List<EyeSide> eyes,
        String jobNumber) {
}
