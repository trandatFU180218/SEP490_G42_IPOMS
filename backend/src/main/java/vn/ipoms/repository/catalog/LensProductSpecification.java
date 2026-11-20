package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.LensProductStatus;

import java.util.Locale;
import vn.ipoms.dto.request.catalog.LensProductFilter;

public final class LensProductSpecification {

    private LensProductSpecification() {
    }

    public static Specification<LensProduct> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("daisyCode")), pattern),
                cb.like(cb.lower(root.get("nameDaisy")), pattern),
                cb.like(cb.lower(root.get("lwCode")), pattern));
    }

    public static Specification<LensProduct> status(LensProductStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<LensProduct> from(LensProductFilter f) {
        return Specification.where(keyword(f.getKeyword()))
                .and(id("lensType", f.getLensTypeId()))
                .and(id("refractiveIndex", f.getRefractiveIndexId()))
                .and(id("coating", f.getCoatingId()))
                .and(id("lensDesign", f.getDesignId()))
                .and(id("lensMaterial", f.getMaterialId()))
                .and(id("lensColor", f.getColorId()))
                .and(id("colorFeature", f.getColorFeatureId()))
                .and(f.isIncludeUnavailable() ? null : status(LensProductStatus.ACTIVE));
    }

    private static Specification<LensProduct> id(String relation, Long id) {
        return id == null ? null : (root, query, cb) -> cb.equal(root.get(relation).get("id"), id);
    }
}
