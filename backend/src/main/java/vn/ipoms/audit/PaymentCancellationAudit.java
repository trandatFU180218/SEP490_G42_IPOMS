package vn.ipoms.audit;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Component;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

@Component
public class PaymentCancellationAudit {

    @PersistenceContext
    private EntityManager entityManager;

    @SuppressWarnings("deprecation")
    public void record(String reason) {
        AuditReaderFactory.get(entityManager)
                .getCurrentRevision(AuditRevision.class, true)
                .setReason(reason);
    }

    public Optional<Cancellation> find(Long paymentRequestId) {
        var results = AuditReaderFactory.get(entityManager).createQuery()
                .forRevisionsOfEntity(PaymentRequest.class, false, true)
                .add(AuditEntity.id().eq(paymentRequestId))
                .add(AuditEntity.property("status").eq(PaymentRequestStatus.CANCELLED))
                .addOrder(AuditEntity.revisionNumber().asc())
                .addProjection(AuditEntity.revisionProperty("userId"))
                .addProjection(AuditEntity.revisionProperty("reason"))
                .setMaxResults(1)
                .getResultList();
        if (results.isEmpty()) {
            return Optional.empty();
        }
        Object[] revision = (Object[]) results.get(0);
        return Optional.of(new Cancellation((Long) revision[0], (String) revision[1]));
    }

    public record Cancellation(Long userId, String reason) { }
}
