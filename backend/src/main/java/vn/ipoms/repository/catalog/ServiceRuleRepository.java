package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.ServiceRule;

import java.util.Collection;
import java.util.List;

public interface ServiceRuleRepository extends JpaRepository<ServiceRule, Long> {

    List<ServiceRule> findByAdditionalServiceIdInOrderByIdAsc(
            Collection<Long> additionalServiceIds);
}
