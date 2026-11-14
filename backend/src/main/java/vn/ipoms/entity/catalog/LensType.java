package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * SV / BF / PAL (lookup). Ids are fixed by the seed, so no generator.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lens_type", uniqueConstraints = {
        @UniqueConstraint(name = "uq_lens_type_code", columnNames = "code"),
        @UniqueConstraint(name = "uq_lens_type_name", columnNames = "name")
})
public class LensType {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "code", nullable = false, length = 10)
    private String code;

    @Column(name = "name", nullable = false, length = 60)
    private String name;
}
