package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.RxOrderStageId;

import java.util.List;

public interface RxOrderStageRepository extends JpaRepository<RxOrderStage, RxOrderStageId> {

    List<RxOrderStage> findByIdRxOrderIdOrderByStageStageNoAsc(Long rxOrderId);

    void deleteByIdRxOrderId(Long rxOrderId);

    boolean existsByIdRxOrderId(Long rxOrderId);
}
