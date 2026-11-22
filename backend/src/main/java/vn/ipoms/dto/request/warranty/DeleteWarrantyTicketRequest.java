package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteWarrantyTicketRequest(
        @NotBlank
        @Size(max = 255)
        String reason) {
}
