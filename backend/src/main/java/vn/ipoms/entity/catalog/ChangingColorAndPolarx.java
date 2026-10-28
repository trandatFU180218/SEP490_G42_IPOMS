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
@Table(name = "changing_color_and_polarx")
public class ChangingColorAndPolarx {

    @Id
    @Column(name = "idchanging_color_and_polarx")
    private Long id;

    @Column(name = "name_polarx", nullable = false, unique = true)
    private String namePolarx;
}
