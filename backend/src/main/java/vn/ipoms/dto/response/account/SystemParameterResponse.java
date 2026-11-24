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
        Integer version,
        /** Who last changed the value (UC-SA-13 step 2); null when the parameter was never changed. */
        UserRef updatedByUser
) {

    public record UserRef(Long id, String username) { }
}
