package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Lens groups of the dashboards (UC-DR-01) and the lens type of the catalog each one stands for. A lens type without a group
 * is not assigned to one silently: the output chart returns it under its own code.
 */
@Getter
@RequiredArgsConstructor
public enum LensGroup {
    FF_PRO("PAL"),
    SV("SV"),
    BF("BF");

    /** {@code lens_type.code}. */
    private final String lensTypeCode;
}
