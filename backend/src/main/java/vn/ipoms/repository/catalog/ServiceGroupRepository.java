package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.ServiceGroup;

public interface ServiceGroupRepository extends JpaRepository<ServiceGroup, Long> {
}
