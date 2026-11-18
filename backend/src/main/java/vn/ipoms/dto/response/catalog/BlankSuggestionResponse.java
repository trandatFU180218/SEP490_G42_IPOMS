package vn.ipoms.dto.response.catalog;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.catalog.Blank;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlankSuggestionResponse {

    private Long id;
    private String blankCode;
    private String name;
    private Double base;
    private String dia;
    private Double refractiveIndex;

    public static BlankSuggestionResponse from(Blank blank) {
        if (blank == null) return null;
        return BlankSuggestionResponse.builder()
                .id(blank.getId())
                .blankCode(blank.getBlankCode())
                .name(blank.getBlankCode() + (blank.getBrand() != null ? " - " + blank.getBrand().getName() : ""))
                .base(blank.getBase() != null ? blank.getBase().doubleValue() : null)
                .dia(blank.getDia() != null ? String.valueOf(blank.getDia()) : null)
                .refractiveIndex(blank.getRefractiveIndex() != null && blank.getRefractiveIndex().getIndexValue() != null
                        ? blank.getRefractiveIndex().getIndexValue().doubleValue()
                        : null)
                .build();
    }
}
