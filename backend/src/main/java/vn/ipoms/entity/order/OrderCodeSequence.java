package vn.ipoms.entity.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Monthly order sequence shared by the whole factory; the row is locked with
 * PESSIMISTIC_WRITE (SELECT ... FOR UPDATE) while a code is generated (DR-09, GBR-CM-16).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "order_code_sequence")
public class OrderCodeSequence {

    /** Month of the sequence as YYMM, the same value as in the order code. */
    @Id
    @Column(name = "yymm", length = 4)
    private String yymm;

    @Builder.Default
    @Column(name = "last_seq", nullable = false)
    private Integer lastSeq = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
