package vn.ipoms.entity.delivery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.order.RxOrder;

import java.time.LocalDateTime;

/**
 * Delivery attempt of an order to its dealer; a failed attempt keeps fail_reason and a new
 * row is created for the next attempt.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "delivery")
public class Delivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iddelivery")
    private Long id;

    @Column(name = "code_delivery", nullable = false)
    private String codeDelivery;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rx_order_id", nullable = false)
    private RxOrder rxOrder;

    /** Shipper. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(name = "delivery_method", nullable = false)
    private String deliveryMethod;

    /** Stored file path / URL of the proof-of-delivery image. */
    @Column(name = "proof_image")
    private String proofImage;

    @Column(name = "fail_reason")
    private String failReason;

    @Column(name = "delivery_at")
    private LocalDateTime deliveryAt;

    /** iduser of the creator. */
    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
