package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.WarrantyTicketSource;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateWarrantyTicketRequest {

    @NotNull
    private Long rxOrderId;

    @NotNull
    private WarrantyTicketSource source;
}
