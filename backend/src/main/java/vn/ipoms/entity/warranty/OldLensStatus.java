package vn.ipoms.entity.warranty;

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
 * Lookup table; ids are seeded manually (no auto-increment) so code can refer to fixed values.
 * Where the old (defective) lens is: kept by the dealer, returned to the factory, scrapped...
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "old_lens_status")
public class OldLensStatus {

    @Id
    @Column(name = "idold_lens_status")
    private Long id;

    @Column(name = "name", nullable = false, unique = true)
    private String name;
}
