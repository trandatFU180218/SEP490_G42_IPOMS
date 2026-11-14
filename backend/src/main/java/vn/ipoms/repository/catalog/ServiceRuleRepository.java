package vn.ipoms.repository.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.ServiceRule;
import vn.ipoms.entity.enums.ActiveStatus;

public interface ServiceRuleRepository extends JpaRepository<ServiceRule, Long> {

    /**
     * Rules of every service with this status, in one query; the service groups them by
     * additional service id. Only the ids of the service and lens type are read, so those
     * rows are not loaded.
     */
    List<ServiceRule> findByAdditionalServiceStatus(ActiveStatus status);
}
