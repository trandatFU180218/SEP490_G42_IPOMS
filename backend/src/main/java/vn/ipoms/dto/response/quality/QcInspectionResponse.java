package vn.ipoms.dto.response.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.quality.QcInspection;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QcInspectionResponse {

    private Long id;
    private Long jobLensId;
    private QcCheckpoint checkpoint;
    private QcResult result;
    private BigDecimal measuredSph;
    private BigDecimal measuredCyl;
    private Integer measuredAxis;
    private Long inspectedById;
    private LocalDateTime inspectedAt;
    private String remarks;

    public static QcInspectionResponse from(QcInspection qc) {
        if (qc == null) return null;
        return QcInspectionResponse.builder()
                .id(qc.getId())
                .jobLensId(qc.getJobLens() != null ? qc.getJobLens().getId() : null)
                .checkpoint(qc.getCheckpoint())
                .result(qc.getResult())
                .measuredSph(qc.getMeasuredSph())
                .measuredCyl(qc.getMeasuredCyl())
                .measuredAxis(qc.getMeasuredAxis())
                .inspectedById(qc.getInspectedBy() != null ? qc.getInspectedBy().getId() : null)
                .inspectedAt(qc.getInspectedAt())
                .remarks(qc.getRemarks())
                .build();
    }
}
