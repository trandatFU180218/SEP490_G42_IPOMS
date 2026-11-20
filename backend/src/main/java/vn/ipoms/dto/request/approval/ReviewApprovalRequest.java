package vn.ipoms.dto.request.approval;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewApprovalRequest {
    @Size(max = 500)
    private String note;
    @NotNull
    private Integer version;

    public String getReason() {
        return note == null || note.isBlank() ? "Approved exceptional request" : note;
    }
}
