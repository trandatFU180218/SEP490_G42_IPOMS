package vn.ipoms.service.common;

import java.math.BigDecimal;
import java.util.Optional;

public interface SystemParameterService {

    /** Reads a required numeric system parameter by key. */
    BigDecimal getRequiredDecimal(String key);

    /** Reads a configured text value, omitting missing and blank values. */
    Optional<String> findText(String key);
}
