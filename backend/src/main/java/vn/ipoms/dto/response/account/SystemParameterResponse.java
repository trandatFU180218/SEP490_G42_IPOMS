package vn.ipoms.dto.response.account;

import vn.ipoms.entity.enums.ParameterValueType;

import java.time.LocalDateTime;

public record SystemParameterResponse(
        Long id,
        String key,
        String value,
        ParameterValueType valueType,
        String minValue,
        String maxValue,
        String unit,
        String description,
        Long updatedBy,
        LocalDateTime updatedAt,
        Integer version
) {
}
