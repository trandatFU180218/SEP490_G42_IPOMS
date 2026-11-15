package vn.ipoms.repository.common;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.common.SystemParameter;

public interface SystemParameterRepository extends JpaRepository<SystemParameter, Long> {

    /** A business parameter by its key, e.g. MAX_DISCOUNT_PERCENT (seeded by Migrate_V11.sql). */
    Optional<SystemParameter> findByParamKey(String paramKey);

    List<SystemParameter> findAllByOrderByParamKeyAsc();
}
