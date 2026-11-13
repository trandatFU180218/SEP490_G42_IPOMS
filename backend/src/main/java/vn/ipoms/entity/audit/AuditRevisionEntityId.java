package vn.ipoms.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class AuditRevisionEntityId implements Serializable {

    @Column(name = "rev")
    private Integer rev;

    @Column(name = "entity_name", length = 255)
    private String entityName;
}
