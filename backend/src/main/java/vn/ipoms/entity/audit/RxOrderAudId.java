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
public class RxOrderAudId implements Serializable {

    @Column(name = "idrx_order")
    private Long rxOrderId;

    @Column(name = "audit_revision_id")
    private Long auditRevisionId;
}
