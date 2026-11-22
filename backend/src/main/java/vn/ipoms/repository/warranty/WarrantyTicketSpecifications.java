package vn.ipoms.repository.warranty;

import jakarta.persistence.criteria.Predicate;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.hibernate.query.sqm.TemporalUnit;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Locale;

public final class WarrantyTicketSpecifications {

    private WarrantyTicketSpecifications() {
    }

    public static Specification<WarrantyTicket> match(
            WarrantyTicketSource source,
            String keyword,
            LocalDate createdFrom,
            LocalDate createdTo,
            LocalDate validFrom,
            LocalDate validTo,
            boolean hasNew,
            boolean hasOngoing) {
        return (ticket, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            var order = ticket.get("rxOrder");

            if (source != null) {
                predicates.add(cb.equal(ticket.get("source"), source));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                var jobs = query.subquery(Long.class);
                var job = jobs.from(ProductionJob.class);
                jobs.select(job.get("id")).where(
                        cb.equal(job.get("orderItem").get("rxOrder"), order),
                        cb.like(cb.lower(job.get("jobNo")), pattern, '!'));
                predicates.add(cb.or(
                        cb.like(cb.lower(ticket.get("ticketCode")), pattern, '!'),
                        cb.like(cb.lower(order.get("orderCode")), pattern, '!'),
                        cb.exists(jobs)));
            }
            if (createdFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        ticket.<LocalDateTime>get("createdAt"), createdFrom.atStartOfDay()));
            }
            if (createdTo != null) {
                predicates.add(cb.lessThan(
                        ticket.<LocalDateTime>get("createdAt"), createdTo.plusDays(1).atStartOfDay()));
            }
            if (validFrom != null || validTo != null) {
                var deliveries = query.subquery(LocalDateTime.class);
                var item = deliveries.from(DeliveryItem.class);
                var delivery = item.get("delivery");
                deliveries.select(cb.greatest(delivery.<LocalDateTime>get("deliveredAt")))
                        .where(cb.equal(item.get("orderItem").get("rxOrder"), order),
                                cb.equal(delivery.get("status"), DeliveryStatus.SUCCESS));

                var hibernate = (HibernateCriteriaBuilder) cb;
                var deliveredAt = cb.coalesce(deliveries, order.<LocalDateTime>get("deliveredDate"));
                var validUntil = hibernate.addDuration(
                        deliveredAt, hibernate.duration(12, TemporalUnit.MONTH));
                if (validFrom != null) {
                    predicates.add(cb.greaterThanOrEqualTo(validUntil, validFrom.atStartOfDay()));
                }
                if (validTo != null) {
                    predicates.add(cb.lessThan(validUntil, validTo.plusDays(1).atStartOfDay()));
                }
            }
            if (hasNew) {
                var requests = query.subquery(Long.class);
                var request = requests.from(WarrantyRequest.class);
                requests.select(request.get("id")).where(
                        cb.equal(request.get("orderItem").get("rxOrder"), order),
                        cb.equal(request.get("requestStatus"), WarrantyRequestStatus.SUBMITTED));
                predicates.add(cb.exists(requests));
            }
            if (hasOngoing) {
                var requests = query.subquery(Long.class);
                var request = requests.from(WarrantyRequest.class);
                requests.select(request.get("id")).where(
                        cb.equal(request.get("orderItem").get("rxOrder"), order),
                        cb.equal(request.get("requestStatus"), WarrantyRequestStatus.ACCEPTED),
                        cb.notEqual(request.get("processingStatus"), WarrantyProcessingStatus.CLOSED));
                predicates.add(cb.exists(requests));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
