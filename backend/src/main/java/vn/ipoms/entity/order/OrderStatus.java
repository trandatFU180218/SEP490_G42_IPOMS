package vn.ipoms.entity.order;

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
 * The 14 order statuses of Table 2.7. Fixed catalog seeded by SQL; code refers to
 * OrderStatusCode, so no generator.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "order_status", uniqueConstraints = {
        @UniqueConstraint(name = "uq_order_status_code", columnNames = "code"),
        @UniqueConstraint(name = "uq_order_status_name", columnNames = "name")
})
public class OrderStatus {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 60)
    private String name;
}
