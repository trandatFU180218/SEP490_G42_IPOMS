package vn.ipoms.dto.response.auth;

import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Result of POST /auth/login and /auth/pin-login. The FE sends accessToken as
 * "Authorization: Bearer ..." and uses the profile fields to pick menus and data scope.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String accessToken;

    /** Always "Bearer". */
    private String tokenType;

    /** Token lifetime in seconds. */
    private long expiresIn;

    private Long userId;
    private String userName;
    private String fullName;

    /** Role names without the ROLE_ prefix, e.g. ["SALES"]. */
    private Set<String> roles;

    /** Set for dealer / branch accounts. */
    private Long dealerId;

    /** Set for branch accounts only; null for head office. */
    private Long branchId;

    /** Set for factory staff accounts. */
    private Long employeeId;
    private boolean mustChangePassword;
}
