package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.production.JobLens;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface JobLensRepository extends JpaRepository<JobLens, Long> {

    @EntityGraph(attributePaths = {"orderEye", "blank", "productionJob"})
    List<JobLens> findByProductionJobId(Long productionJobId);

    @EntityGraph(attributePaths = {"orderEye", "blank", "productionJob"})
    List<JobLens> findByProductionJobIdIn(Collection<Long> productionJobIds);

    @Query("select l.productionJob.id, count(l) from JobLens l where l.productionJob.id in :jobIds group by l.productionJob.id")
    List<Object[]> countByProductionJobIdIn(@Param("jobIds") Collection<Long> jobIds);

    @EntityGraph(attributePaths = {"orderEye", "blank", "productionJob.orderItem.rxOrder"})
    Optional<JobLens> findByOrderEyeId(Long orderEyeId);

    List<JobLens> findByLensStatus(LensStatus status);

    /** Every lens of an order line, over all its jobs (active or stopped), with the job and eye loaded. */
    @EntityGraph(attributePaths = {"productionJob", "orderEye"})
    List<JobLens> findByProductionJobOrderItemId(Long orderItemId);
}
