package vn.ipoms.entity.common;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.envers.Audited;
import vn.ipoms.entity.enums.ParameterValueType;

import java.time.LocalDateTime;

/**
 * Configurable value used by the business rules (DR-26, UC-SA-13, GBR-SA-06), read by param_key.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "system_parameter", uniqueConstraints =
        @UniqueConstraint(name = "uq_system_parameter_key", columnNames = "param_key"))
public class SystemParameter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "param_key", nullable = false, length = 60)
    private String paramKey;

    @Column(name = "param_value", nullable = false)
    private String paramValue;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 10)
    private ParameterValueType valueType = ParameterValueType.INT;

    @Column(name = "min_value", length = 30)
    private String minValue;

    @Column(name = "max_value", length = 30)
    private String maxValue;

    @Column(name = "unit", length = 10)
    private String unit;

    @Column(name = "description")
    private String description;

    @Column(name = "updated_by")
    private Long updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
