package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPrescriptionEyeResponse {

    private String eye;
    private Double sph;
    private Double cyl;
    private Double axis;
    private Double add;
    private Integer quantity;
}
