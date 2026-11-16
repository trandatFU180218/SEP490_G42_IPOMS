package vn.ipoms.dto.response.catalog;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.order.ReasonCategory;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReasonCategoryResponse {

    private Long id;
    private String code;
    private String name;
    private String group;

    public static ReasonCategoryResponse from(ReasonCategory rc) {
        if (rc == null) return null;
        return ReasonCategoryResponse.builder()
                .id(rc.getId())
                .code("RC_" + rc.getId())
                .name(rc.getName())
                .group("CANNOT_PRODUCE")
                .build();
    }
}
