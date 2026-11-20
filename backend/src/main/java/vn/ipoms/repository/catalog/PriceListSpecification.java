package vn.ipoms.repository.catalog;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.catalog.PriceListFilter;
import vn.ipoms.entity.catalog.PriceList;

public final class PriceListSpecification {
    private PriceListSpecification() { }

    public static Specification<PriceList> from(PriceListFilter filter) {
        return (root, query, cb) -> {
            var result = cb.conjunction();
            if (StringUtils.hasText(filter.getKeyword())) {
                result = cb.and(result, cb.like(cb.lower(root.get("versionCode")),
                        "%" + filter.getKeyword().trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (filter.getStatus() != null) result = cb.and(result, cb.equal(root.get("status"), filter.getStatus()));
            return result;
        };
    }
}
