package vn.ipoms.repository.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import vn.ipoms.entity.enums.LensGroup;

/** Reading helpers of the report repositories. */
@RequiredArgsConstructor
abstract class ReportQueries {

    private final NamedParameterJdbcTemplate jdbc;

    /** Maps each row to the record whose components are named after the columns; a missing column fails at once. */
    <T> List<T> rows(Class<T> type, String sql, Map<String, Object> params) {
        return jdbc.query(sql, params, new DataClassRowMapper<>(type));
    }

    <T> T value(Class<T> type, String sql, Map<String, Object> params) {
        return jdbc.queryForObject(sql, params, type);
    }

    Number number(String sql, Map<String, Object> params) {
        Number value = jdbc.queryForObject(sql, params, Number.class);
        return value == null ? 0 : value;
    }

    BigDecimal decimal(String sql, Map<String, Object> params) {
        BigDecimal value = jdbc.queryForObject(sql, params, BigDecimal.class);
        return value == null ? BigDecimal.ZERO : value;
    }

    Map<String, Object> period(LocalDate from, LocalDate to) {
        Map<String, Object> params = new HashMap<>();
        params.put("from", from.atStartOfDay());
        params.put("to", to.plusDays(1).atStartOfDay());

        return params;
    }

    /** Adds :lensGroup, the lens type code of the chosen group (null = all lenses). */
    Map<String, Object> period(LocalDate from, LocalDate to, String lensGroup) {
        Map<String, Object> params = period(from, to);
        params.put("lensGroup", lensGroup == null ? null : LensGroup.valueOf(lensGroup).getLensTypeCode());

        return params;
    }
}
