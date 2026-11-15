package vn.ipoms.dto.response.production;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionRouteResponse {

    private Long id;
    private String code;
    private String name;
    private List<Long> stageIds;
    private List<CoatingRef> coatings;

    @JsonProperty("isActive")
    @Builder.Default
    private boolean active = true;

    private String updatedBy;
    private String updatedAt;
    private Integer version;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoatingRef {
        private Long id;
        private String name;
    }
}
