package vn.ipoms.dto.request.catalog;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PublishPriceListRequest {
    @NotNull
    private Integer version;
    public String getReason() { return "Publish price list"; }
}
