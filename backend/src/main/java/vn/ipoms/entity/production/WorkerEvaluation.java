package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;

import java.time.LocalDateTime;

/**
 * Periodic evaluation of a worker: one per employee per evaluationPeriod (yyyy-MM).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "worker_evaluation",
        uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "evaluation_period"}))
public class WorkerEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idworker_evaluation")
    private Long id;

    @Column(name = "evaluation_code", nullable = false, unique = true, length = 30)
    private String evaluationCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluator_id", nullable = false)
    private User evaluator;

    @Column(name = "evaluation_period", nullable = false, length = 7)
    private String evaluationPeriod;

    @Column(name = "ranking", nullable = false, length = 20)
    private String ranking;

    @Column(name = "comments", columnDefinition = "TEXT")
    private String comments;

    @Column(name = "retraining_plan", columnDefinition = "TEXT")
    private String retrainingPlan;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "evaluated_at", nullable = false)
    private LocalDateTime evaluatedAt;
}
