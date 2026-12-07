package vn.ipoms.repository.warranty;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.dto.request.warranty.WarrantyRequestFilter;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

public final class WarrantyRequestSpecifications {

    private WarrantyRequestSpecifications() {
    }

    public static Specification<WarrantyRequest> match(WarrantyRequestFilter filter) {
        return (root, query, cb) -> {
            if (filter == null) {
                return cb.conjunction();
            }

            var predicates = new ArrayList<Predicate>();
            var order = root.get("orderItem").get("rxOrder");

            List<WarrantyRequestStatus> statusList = parseEnumList(
                    filter.getRequestStatus(), WarrantyRequestStatus::valueOf);
            if (!statusList.isEmpty()) {
                predicates.add(root.get("requestStatus").in(statusList));
            }

            List<WarrantyProcessingStatus> procList = parseEnumList(
                    filter.getProcessingStatus(), WarrantyProcessingStatus::valueOf);
            if (!procList.isEmpty()) {
                predicates.add(root.get("processingStatus").in(procList));
            }

            if (filter.getWarrantyResult() != null) {
                predicates.add(cb.equal(root.get("warrantyResult"), filter.getWarrantyResult()));
            }

            if (filter.getReleased() != null) {
                if (Boolean.TRUE.equals(filter.getReleased())) {
                    predicates.add(cb.isNotNull(root.get("releasedAt")));
                } else {
                    predicates.add(cb.isNull(root.get("releasedAt")));
                }
            }

            if (Boolean.TRUE.equals(filter.getProductionReady())) {
                predicates.add(cb.isNull(root.get("releasedAt")));
            }

            if (filter.getOrderId() != null) {
                predicates.add(cb.equal(order.get("id"), filter.getOrderId()));
            }

            if (filter.getTicketId() != null) {
                var ticketSubquery = query.subquery(Long.class);
                var ticket = ticketSubquery.from(WarrantyTicket.class);
                ticketSubquery.select(ticket.get("id")).where(
                        cb.equal(ticket.get("id"), filter.getTicketId()),
                        cb.equal(ticket.get("rxOrder"), order),
                        cb.isNull(ticket.get("deletedAt")));
                predicates.add(cb.exists(ticketSubquery));
            }

            if (filter.getKeyword() != null && !filter.getKeyword().isBlank()) {
                String pattern = "%" + filter.getKeyword().strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern, '!'),
                        cb.like(cb.lower(order.get("orderCode")), pattern, '!'),
                        cb.like(cb.lower(order.get("customerName")), pattern, '!')));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static <E> List<E> parseEnumList(String raw, Function<String, E> parser) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return parser.apply(s);
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }
}
