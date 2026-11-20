package vn.ipoms.dto.request.catalog;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LensProductFilter {
    @Size(max = 100) private String keyword;
    private Long lensTypeId;
    private Long refractiveIndexId;
    private Long coatingId;
    private Long designId;
    private Long materialId;
    private Long colorId;
    private Long colorFeatureId;
    private String availability;
    private boolean includeUnavailable;
}
