package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StationLensDetailResponse {

    private Long jobLensId;
    private String eyeSide;
    private BigDecimal sph;
    private BigDecimal cyl;
    private Integer axis;
    private BigDecimal addPower;
    private BigDecimal pdFar;
    private BigDecimal pdNear;
    private Integer dia;
    private LensStatus lensStatus;

    // Blank details
    private Long blankId;
    private String blankCode;

    public static StationLensDetailResponse from(JobLens lens) {
        if (lens == null) return null;
        OrderEye eye = lens.getOrderEye();
        return StationLensDetailResponse.builder()
                .jobLensId(lens.getId())
                .eyeSide(eye != null && eye.getSide() != null ? eye.getSide().name() : null)
                .sph(eye != null ? eye.getSph() : null)
                .cyl(eye != null ? eye.getCyl() : null)
                .axis(eye != null ? eye.getAxis() : null)
                .addPower(eye != null ? eye.getAddPower() : null)
                .pdFar(eye != null ? eye.getPdFar() : null)
                .pdNear(eye != null ? eye.getPdNear() : null)
                .dia(eye != null ? eye.getDia() : null)
                .lensStatus(lens.getLensStatus())
                .blankId(lens.getBlank() != null ? lens.getBlank().getId() : null)
                .blankCode(lens.getBlank() != null ? lens.getBlank().getBlankCode() : null)
                .build();
    }
}
