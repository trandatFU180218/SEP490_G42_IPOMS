package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.production.ProductionStage;

import java.util.List;
import java.util.Optional;

public interface ProductionStageRepository extends JpaRepository<ProductionStage, Long> {

    Optional<ProductionStage> findByStageNo(Integer stageNo);

    Optional<ProductionStage> findByName(String name);

    List<ProductionStage> findAllByOrderByStageNoAsc();
}
