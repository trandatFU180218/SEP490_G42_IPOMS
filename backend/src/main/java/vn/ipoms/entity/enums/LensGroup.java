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
    FF_PRO("PAL", "FF PRO"),
    SV("SV", "SV"),
    BF("BF", "BF");

    /** {@code lens_type.code}. */
    private final String lensTypeCode;

    /** Name shown on the screens and in the Excel files. */
    private final String displayName;

    /** Shown name of a lens type code; a type without a group is shown by its code. */
    public static String displayNameOf(String lensTypeCode) {
        for (LensGroup group : values()) {
            if (group.lensTypeCode.equals(lensTypeCode)) {
                return group.displayName;
            }
        }

        return lensTypeCode;
    }
}
