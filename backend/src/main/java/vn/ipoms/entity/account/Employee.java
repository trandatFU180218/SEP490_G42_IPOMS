package vn.ipoms.entity.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.experimental.SuperBuilder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.BaseEntity;


/**
 * Internal staff; production workers may have no web account and sign in at stations with
 * code + PIN.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "employee", uniqueConstraints = {
        @UniqueConstraint(name = "uq_employee_user", columnNames = "user_id"),
        @UniqueConstraint(name = "uq_employee_code", columnNames = "employee_code"),
        @UniqueConstraint(name = "uq_employee_sales_code", columnNames = "sales_code")
})
public class Employee extends BaseEntity {

    /** Web account, optional. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "employee_code", nullable = false, length = 20)
    private String employeeCode;

    /** Sales only, used in the order code (GBR-CM-16). */
    @Column(name = "sales_code", length = 20)
    private String salesCode;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "phone", length = 15)
    private String phone;

    @Column(name = "department", nullable = false, length = 30)
    private String department;

    @Column(name = "position", length = 50)
    private String position;

    /** BCrypt hash of the station PIN. */
    @NotAudited
    @Column(name = "pin_hash", length = 100)
    private String pinHash;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ActiveStatus status = ActiveStatus.ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
