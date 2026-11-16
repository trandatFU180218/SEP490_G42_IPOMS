package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.dto.response.order.OrderEyeResponse;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionSetupItemResponse {

    private Long itemId;
    private Long lensId;
    private String lensName;
    private String lensType;
    private String lensDesign;
    private String refractiveIndex;
    private String coatingName;
    private boolean skipArCoat;
    private boolean ultraThin;
    private Object frameSize;
    private Double requestedBase;
    private Double technicalLimit;
    private List<OrderEyeResponse> eyes;
}
