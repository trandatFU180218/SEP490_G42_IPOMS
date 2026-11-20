package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.UserAccountStatus;

@Getter
@Setter
public class UserFilter {

    @Size(max = 100)
    private String keyword;

    private UserAccountStatus status;

    private Long roleId;
}
