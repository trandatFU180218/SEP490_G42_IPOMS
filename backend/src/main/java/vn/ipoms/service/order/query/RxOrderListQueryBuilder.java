package vn.ipoms.service.order.query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.order.RxOrderSpecification;
import vn.ipoms.service.order.common.RxOrderAccessScope;
import vn.ipoms.util.AppConstants;

/** Filter, data scope and sort of the RX order list and its Excel export. */
@Component
@RequiredArgsConstructor
public class RxOrderListQueryBuilder {

    /** Sortable columns of the order list: FE name -> entity path; anything else is 400. */
    private static final Map<String, String> ORDER_SORT_FIELDS = Map.of(
            "createdAt", "submittedAt",
            "submittedAt", "submittedAt",
            "orderCode", "orderCode",
            "customerName", "customerName",
            "dealerName", "dealer.name",
            "branchName", "branch.name",
            "retailTotal", "retailTotal",
            "status", "orderStatus.id",
            "salesName", "salesEmployee.fullName");

    private final RxOrderAccessScope accessScope;

    /** CS sees submitted and released orders only; the others also see their own drafts. Always within the data scope. */
    public Specification<RxOrder> buildSpec(RxOrderFilter filter, Long userId, boolean csView) {
        return Specification.where(RxOrderSpecification.notDeleted())
                .and(csView
                        ? RxOrderSpecification.csKeyword(filter.getKeyword())
                        : RxOrderSpecification.keyword(filter.getKeyword()))
                .and(RxOrderSpecification.statusIn(filter.getStatusCodes()))
                .and(RxOrderSpecification.submittedFrom(filter.getFromDate()))
                .and(RxOrderSpecification.submittedTo(filter.getToDate()))
                .and(RxOrderSpecification.dealer(filter.getDealerId()))
                .and(RxOrderSpecification.branch(filter.getBranchId()))
                .and(RxOrderSpecification.recallPending(filter.getRecallPending()))
                .and(csView
                        ? RxOrderSpecification.submittedAndReleasedForCs()
                        : RxOrderSpecification.draftVisibleTo(userId))
                .and(accessScope.listScope(filter, userId));
    }

    /** Maps FE sort names to entity paths, adds the tie-breakers and caps the page size. */
    public Pageable toPageable(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), AppConstants.MAX_PAGE_SIZE),
                toSort(pageable.getSort()));
    }

    /** Orders with equal sort values follow the order code, descending (GBR-CM-24); id keeps paging stable. */
    public Sort toSort(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String property = ORDER_SORT_FIELDS.get(order.getProperty());
            if (property == null) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            orders.add(order.withProperty(property));
        }

        if (sort.getOrderFor("orderCode") == null) {
            orders.add(Sort.Order.desc("orderCode"));
        }
        orders.add(Sort.Order.desc("id"));

        return Sort.by(orders);
    }
}
