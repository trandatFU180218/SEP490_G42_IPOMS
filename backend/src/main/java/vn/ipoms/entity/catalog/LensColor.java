package vn.ipoms.entity.catalog;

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
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lens_color")
public class LensColor {

    @Id
    @Column(name = "idlens_color")
    private Long id;

    @Column(name = "name_color", nullable = false, unique = true)
    private String nameColor;
}
