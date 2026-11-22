package vn.ipoms.dto.response.dealer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Branch in the branch dropdown of the order form. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BranchResponse {

    private Long id;

    /** Label of the branch dropdown. */
    private String name;

    private String branchCode;
    private String address;
}
