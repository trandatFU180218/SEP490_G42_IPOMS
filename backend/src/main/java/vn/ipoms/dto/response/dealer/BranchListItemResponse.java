package vn.ipoms.dto.response.dealer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.ActiveStatus;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BranchListItemResponse {

    private Long id;
    private String branchCode;
    private String branchName;
    private String deliveryAddress;
    private String receiverName;
    private String phone;
    private String email;
    private ActiveStatus status;
    private String loginUsername;
}
