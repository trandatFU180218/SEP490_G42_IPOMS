package vn.ipoms.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

/** Sort parameters of list endpoints: only the columns a screen shows may be sorted on (GBR-CM-21). */
public final class SortRules {
    private SortRules() { }

    /** Throws 400 BAD_REQUEST when the request sorts on a property outside {@code allowed}. */
    public static Pageable allowOnly(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
        }
        return pageable;
    }
}
