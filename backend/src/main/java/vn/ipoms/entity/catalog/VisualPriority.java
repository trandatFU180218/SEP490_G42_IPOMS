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
@Table(name = "visual_priority")
public class VisualPriority {

    @Id
    @Column(name = "idvisual_priority")
    private Long id;

    @Column(name = "name_priority", nullable = false, unique = true)
    private String namePriority;
}
