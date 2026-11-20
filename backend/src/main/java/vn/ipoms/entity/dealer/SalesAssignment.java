package vn.ipoms.entity.dealer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;

import java.time.LocalDateTime;

/**
 * History of the Sales in charge of a dealer; the current row has end_at = NULL and the
 * generated column current_flag keeps it unique per dealer in MySQL (DR-18).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "sales_assignment", indexes =
        @Index(name = "idx_sales_assignment_employee", columnList = "sales_employee_id, end_at"))
public class SalesAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false)
    private Dealer dealer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_employee_id", nullable = false)
    private Employee salesEmployee;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    /** NULL = current assignment. */
    @Column(name = "end_at")
    private LocalDateTime endAt;

    @Column(name = "reason")
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;
}
