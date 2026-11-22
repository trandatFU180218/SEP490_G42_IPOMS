package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class DecideRecallRequest {

    @NotNull
    private Boolean approved;

    @Size(max = 255)
    private String note;

    @AssertTrue(message = "A decline reason is required.")
    public boolean isDeclineNoteValid() {
        return !Boolean.FALSE.equals(approved) || (note != null && !note.isBlank());
    }
}
