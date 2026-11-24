package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;
import java.util.List;

/**
 * Every declared lookup value of the lens catalog (UC-SA-11 step 4 / 6.1), including values no product uses yet,
 * so the product form and the lookup filters (UC-DR-09) can offer them.
 */
public record CatalogAttributesResponse(
        List<NamedRef> brands,
        List<LensTypeRef> lensTypes,
        List<NamedRef> designs,
        List<NamedRef> visionZones,
        List<NamedRef> materials,
        List<NamedRef> colors,
        List<NamedRef> colorFeatures,
        List<RefractiveIndexRef> refractiveIndexes,
        List<CoatingRef> coatings,
        List<NamedRef> serviceGroups
) {

    public record NamedRef(Long id, String name) { }

    public record LensTypeRef(Long id, String code, String name) { }

    /** value: refractive_index.index_value, e.g. 1.56. */
    public record RefractiveIndexRef(Long id, String name, BigDecimal value) { }

    /** hasArCoat = false: Coat One, stage 4 AR Coat is not suggested. */
    public record CoatingRef(Long id, String name, boolean hasArCoat) { }
}
