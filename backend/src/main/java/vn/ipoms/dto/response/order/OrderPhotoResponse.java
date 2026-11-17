package vn.ipoms.dto.response.order;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Product photo of an RX order; the file itself is read from GET /rx-orders/{id}/photos/{photoId}. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderPhotoResponse {

    private Long id;

    /** Original file name shown to the user. */
    private String fileName;

    private String mimeType;

    /** Bytes. */
    private Integer fileSize;

    private LocalDateTime uploadedAt;
}
