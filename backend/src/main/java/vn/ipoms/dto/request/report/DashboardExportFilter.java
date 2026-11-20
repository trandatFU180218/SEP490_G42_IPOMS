package vn.ipoms.dto.request.report;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DashboardExportFilter extends DashboardFilter {
    @NotBlank @Size(max = 40)
    private String metric;
    @Size(max = 180)
    private String key;
}
