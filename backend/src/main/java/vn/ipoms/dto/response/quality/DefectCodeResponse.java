package vn.ipoms.dto.response.quality;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.quality.DefectCode;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectCodeResponse {

    private Long id;
    private String code;
    private String name;
    private String defectGroupCode;
    private Long defectGroupId;

    @JsonProperty("isActive")
    private boolean active;

    private Integer usageCount;
    private Integer version;

    public static DefectCodeResponse from(DefectCode code) {
        if (code == null) return null;
        return DefectCodeResponse.builder()
                .id(code.getId())
                .code(code.getCode())
                .name(code.getName())
                .defectGroupCode(code.getDefectGroup() != null ? code.getDefectGroup().getCode() : null)
                .defectGroupId(code.getDefectGroup() != null ? code.getDefectGroup().getId() : null)
                .active(code.isActive())
                .usageCount(0)
                .version(code.getVersion())
                .build();
    }
}
