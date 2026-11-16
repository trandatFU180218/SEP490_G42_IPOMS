package vn.ipoms.dto.request.production;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProductionJobRequest {

    @NotNull
    private Long orderItemId;

    @NotBlank
    private String jobNo;

    private Long routeId;

    /**
     * Danh sách stage ID do Lab Leader tích chọn thủ công (nếu không dùng route mẫu).
     */
    private java.util.List<Long> stageIds;
}
