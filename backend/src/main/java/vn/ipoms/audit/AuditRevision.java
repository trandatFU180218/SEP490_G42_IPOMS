package vn.ipoms.audit;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.ModifiedEntityNames;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

import java.util.HashSet;
import java.util.Set;

/** Revision metadata shared by the Envers *_AUD rows. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "audit_revision")
@RevisionEntity(AuditRevisionListener.class)
public class AuditRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    @Column(name = "id")
    private Integer id;

    @RevisionTimestamp
    @Column(name = "`timestamp`", nullable = false)
    private Long timestamp;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Builder.Default
    @ModifiedEntityNames
    @ElementCollection
    @CollectionTable(name = "audit_revision_entity", joinColumns = @JoinColumn(name = "rev"))
    @Column(name = "entity_name", nullable = false, length = 255)
    private Set<String> modifiedEntityNames = new HashSet<>();
}
