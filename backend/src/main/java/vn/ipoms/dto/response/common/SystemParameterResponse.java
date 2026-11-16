package vn.ipoms.dto.response.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.common.SystemParameter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemParameterResponse {

    private String key;
    private String value;
    private String valueType;
    private String minValue;
    private String maxValue;
    private String unit;
    private String description;
    private Integer version;

    public static SystemParameterResponse from(SystemParameter sp) {
        if (sp == null) return null;
        return SystemParameterResponse.builder()
                .key(sp.getParamKey())
                .value(sp.getParamValue())
                .valueType(sp.getValueType() != null ? sp.getValueType().name() : null)
                .minValue(sp.getMinValue())
                .maxValue(sp.getMaxValue())
                .unit(sp.getUnit())
                .description(sp.getDescription())
                .version(sp.getVersion())
                .build();
    }
}
