package vn.ipoms.audit;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.repository.account.UserRepository;

/** Reads the user-facing Dealer history from the single Envers audit store. */
@Component
@RequiredArgsConstructor
public class DealerAuditHistoryReader {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final EntityManager entityManager;
    private final UserRepository userRepository;

    @SuppressWarnings("unchecked")
    public List<DealerResponse.HistoryEntry> read(Long dealerId) {
        List<Object[]> revisions = AuditReaderFactory.get(entityManager).createQuery()
                .forRevisionsOfEntity(Dealer.class, false, true)
                .add(AuditEntity.id().eq(dealerId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();
        List<DealerResponse.HistoryEntry> history = new ArrayList<>();
        Dealer previous = null;
        for (Object[] row : revisions) {
            Dealer current = (Dealer) row[0];
            AuditRevision revision = (AuditRevision) row[1];
            RevisionType type = (RevisionType) row[2];
            LocalDateTime at = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(revision.getTimestamp()), BUSINESS_ZONE);
            String by = revision.getUserId() == null ? "SYSTEM"
                    : userRepository.findById(revision.getUserId())
                            .map(user -> user.getUsername()).orElse(String.valueOf(revision.getUserId()));
            if (type == RevisionType.ADD) {
                history.add(entry(at, by, "CREATED", null, null, current.getDealerCode(), revision.getReason()));
            } else if (previous != null) {
                changed(history, at, by, "CODE_VERIFIED", "dealerCode",
                        previous.getDealerCode(), current.getDealerCode(), revision.getReason());
                changed(history, at, by, "CREDIT_TERMS", "creditLimit",
                        previous.getCreditLimit(), current.getCreditLimit(), revision.getReason());
                changed(history, at, by, "CREDIT_TERMS", "paymentTermDays",
                        previous.getPaymentTermDays(), current.getPaymentTermDays(), revision.getReason());
                changed(history, at, by, "CREDIT_TERMS", "debtNote",
                        previous.getDebtNote(), current.getDebtNote(), revision.getReason());
                changed(history, at, by, "STATUS", "status",
                        previous.getStatus(), current.getStatus(), revision.getReason());
            }
            previous = current;
        }
        return history.reversed();
    }

    /**
     * UC-AC-02 History tab: every Sales in charge of the dealer as a change row (who assigned, when, previous Sales,
     * new Sales, reason), read from sales_assignment, the record of reassignments (UC-AC-04).
     *
     * @param newestFirst assignments of one dealer, newest first (SalesAssignmentRepository.findHistoryByDealerId)
     */
    public static List<DealerResponse.HistoryEntry> salesReassignments(List<SalesAssignment> newestFirst) {
        List<DealerResponse.HistoryEntry> rows = new ArrayList<>();
        for (int i = 0; i < newestFirst.size(); i++) {
            SalesAssignment assignment = newestFirst.get(i);
            SalesAssignment previous = i + 1 < newestFirst.size() ? newestFirst.get(i + 1) : null;
            rows.add(new DealerResponse.HistoryEntry(assignment.getStartAt(),
                    assignment.getAssignedBy() == null ? "SYSTEM" : assignment.getAssignedBy().getUsername(),
                    "SALES_REASSIGNED", "salesInCharge",
                    previous == null ? null : previous.getSalesEmployee().getFullName(),
                    assignment.getSalesEmployee().getFullName(), assignment.getReason()));
        }
        return rows;
    }

    private void changed(List<DealerResponse.HistoryEntry> rows, LocalDateTime at, String by,
            String action, String field, Object oldValue, Object newValue, String reason) {
        if (!Objects.equals(oldValue, newValue)) {
            rows.add(entry(at, by, action, field, text(oldValue), text(newValue), reason));
        }
    }

    private DealerResponse.HistoryEntry entry(LocalDateTime at, String by, String action,
            String field, String oldValue, String newValue, String reason) {
        return new DealerResponse.HistoryEntry(at, by, action, field, oldValue, newValue, reason);
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }
}
