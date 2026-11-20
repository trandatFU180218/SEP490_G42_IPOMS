package vn.ipoms.dto.response.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.quality.DefectGroup;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectGroupResponse {

    private Long id;
    private String code;
    private String name;
    private Integer version;

    public static DefectGroupResponse from(DefectGroup group) {
        if (group == null) return null;
        return DefectGroupResponse.builder()
                .id(group.getId())
                .code(group.getCode())
                .name(group.getName())
                .version(group.getVersion())
                .build();
    }
}
