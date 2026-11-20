package vn.ipoms.dto.request.catalog;

import java.math.BigDecimal;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.BlankType;

@Getter
@Setter
public class BlankFilter {
    @Size(max = 30) private String keyword;
    private Long refractiveIndexId;
    private Long materialId;
    private Long brandId;
    private Integer dia;
    private BigDecimal base;
    private BigDecimal addPower;
    private BlankType blankType;
}
