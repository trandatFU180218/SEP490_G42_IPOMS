package vn.ipoms.entity.account;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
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
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.BaseEntity;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Login account of every web user: staff, dealer head office, branch (UC-AU, UC-SA-02).
 * The owner points to the account: employee.user_id, dealer.head_office_user_id or branch.user_id.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "user_account", uniqueConstraints = {
        @UniqueConstraint(name = "uq_user_account_username", columnNames = "username"),
        @UniqueConstraint(name = "uq_user_account_email", columnNames = "email")
})
public class User extends BaseEntity {

    @Column(name = "username", nullable = false, length = 50)
    private String username;

    /** BCrypt hash. */
    @NotAudited
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "email", length = 100)
    private String email;

    @Column(name = "phone", length = 15)
    private String phone;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserAccountStatus status = UserAccountStatus.ACTIVE;

    @Builder.Default
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Builder.Default
    @Column(name = "failed_login_count", nullable = false)
    private Integer failedLoginCount = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    /** JWTs issued before this time are rejected after security-sensitive administration. */
    @Column(name = "auth_valid_after")
    private LocalDateTime authValidAfter;

    @NotAudited
    @Column(name = "station_auth_valid_after")
    private LocalDateTime stationAuthValidAfter;

    /** Soft delete (DR-08). */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Builder.Default
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<UserRole> userRoles = new HashSet<>();

    public void addRole(Role role, User assignedBy) {
        userRoles.add(UserRole.builder()
                .id(new UserRoleId(getId(), role.getId()))
                .user(this)
                .role(role)
                .assignedBy(assignedBy)
                .build());
    }
}
