package vn.ipoms.entity.common;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Counter for business codes: one row per code type and period (GBR-CM-16, GBR-CM-28).
 * The row is locked with PESSIMISTIC_WRITE (SELECT ... FOR UPDATE) while a code is generated,
 * so two transactions never get the same seq. Rules: docs/code-rules.md.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "code_sequence")
public class CodeSequence {

    @EmbeddedId
    private CodeSequenceId id;

    /** Last seq handed out in this period; the next code uses lastSeq + 1. */
    @Builder.Default
    @Column(name = "last_seq", nullable = false)
    private Integer lastSeq = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
