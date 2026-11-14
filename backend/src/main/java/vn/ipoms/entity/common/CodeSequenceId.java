package vn.ipoms.entity.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.CodeType;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class CodeSequenceId implements Serializable {

    @Enumerated(EnumType.STRING)
    @Column(name = "code_type", length = 10)
    private CodeType codeType;

    /** YYMM, or YYMMDD for HC / AR (Vietnam time). */
    @Column(name = "period", length = 6)
    private String period;
}
