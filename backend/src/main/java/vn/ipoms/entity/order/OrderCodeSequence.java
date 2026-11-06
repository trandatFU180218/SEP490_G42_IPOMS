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

/**
 * Last order code sequence used in a month, shared by the whole factory (GBR-CM-16). The row of
 * the month is locked while a code is generated, so two orders submitted at the same time never
 * get the same number. A new month starts with a new row, so the sequence restarts at 001.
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
    @Column(name = "period", length = 4)
    private String period;

    @Builder.Default
    @Column(name = "last_seq", nullable = false)
    private Integer lastSeq = 0;
}
