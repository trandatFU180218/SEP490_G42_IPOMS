package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Coating of a lens product; hasArCoat pre-selects stage 4 (AR Coat) when the Lab Leader
 * sets the order stages (GBR-LL-10).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "coating", uniqueConstraints =
        @UniqueConstraint(name = "uq_coating_name", columnNames = "name"))
public class Coating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** false = Coat One: stage 4 AR Coat is not suggested. */
    @Builder.Default
    @Column(name = "has_ar_coat", nullable = false)
    private boolean hasArCoat = true;
}
