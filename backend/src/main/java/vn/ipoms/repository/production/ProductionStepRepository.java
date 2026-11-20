package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.production.ProductionStep;

import java.util.List;

public interface ProductionStepRepository extends JpaRepository<ProductionStep, Long> {

    List<ProductionStep> findByStageIdOrderBySeqAsc(Long stageId);

    List<ProductionStep> findAllByOrderByStageIdAscSeqAsc();

    boolean existsByStageIdAndNameIgnoreCase(Long stageId, String name);
    boolean existsByStageIdAndNameIgnoreCaseAndIdNot(Long stageId, String name, Long id);
}
