package vn.ipoms.service.common;

import java.math.BigDecimal;

public interface SystemParameterService {

    /** Reads a required numeric system parameter by key. */
    BigDecimal getRequiredDecimal(String key);
}
