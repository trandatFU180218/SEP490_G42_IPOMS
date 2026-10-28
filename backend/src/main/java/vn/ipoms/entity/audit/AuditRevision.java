package vn.ipoms.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One change set (revision); the snapshot rows of each changed entity (e.g. RxOrderAud)
 * point to it.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "audit_revision")
public class AuditRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** Epoch millis. */
    @Column(name = "`timestamp`", nullable = false)
    private Long timestamp;

    /** iduser who made the change. */
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "ref_type")
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;
}
