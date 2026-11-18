package vn.ipoms.dto.request.quality;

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
public class SaveDefectCodeRequest {
    private String code;
    private String name;
    private Long defectGroupId;
    private Integer version;
}
