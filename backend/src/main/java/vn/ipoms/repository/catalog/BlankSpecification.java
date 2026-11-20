package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.catalog.BlankFilter;
import vn.ipoms.entity.catalog.Blank;

public final class BlankSpecification {
    private BlankSpecification() { }

    public static Specification<Blank> from(BlankFilter f) {
        return (root, query, cb) -> {
            var result = cb.isTrue(root.get("catalogImport").get("current"));
            if (StringUtils.hasText(f.getKeyword())) result = cb.and(result,
                    cb.like(cb.lower(root.get("blankCode")), "%"+f.getKeyword().trim().toLowerCase()+"%"));
            if (f.getRefractiveIndexId()!=null) result=cb.and(result,cb.equal(root.get("refractiveIndex").get("id"),f.getRefractiveIndexId()));
            if (f.getMaterialId()!=null) result=cb.and(result,cb.equal(root.get("lensMaterial").get("id"),f.getMaterialId()));
            if (f.getBrandId()!=null) result=cb.and(result,cb.equal(root.get("brand").get("id"),f.getBrandId()));
            if (f.getDia()!=null) result=cb.and(result,cb.equal(root.get("dia"),f.getDia()));
            if (f.getBase()!=null) result=cb.and(result,cb.equal(root.get("base"),f.getBase()));
            if (f.getAddPower()!=null) result=cb.and(result,cb.equal(root.get("addPower"),f.getAddPower()));
            if (f.getBlankType()!=null) result=cb.and(result,cb.equal(root.get("blankType"),f.getBlankType()));
            return result;
        };
    }
}
