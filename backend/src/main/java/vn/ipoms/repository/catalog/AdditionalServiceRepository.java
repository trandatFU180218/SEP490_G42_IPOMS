package vn.ipoms.repository.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.AdditionalService;

public interface AdditionalServiceRepository extends JpaRepository<AdditionalService, Long> {

    /** E.g. the mandatory over-spec service, code 015027 (GBR-02). */
    Optional<AdditionalService> findByServiceCode(String serviceCode);
}
