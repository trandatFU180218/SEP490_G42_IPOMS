package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;

import java.util.List;

public interface ProductionJobService {

    /**
     * Lab Leader approves order item and creates the ORIGINAL LensWare job (UC-LL-01).
     * Gán mã job và khởi tạo các công đoạn sản xuất dựa trên order stages hoặc stageIds được chọn.
     */
    ProductionJob approveAndCreateJob(Long orderItemId, String jobNo, Long routeId, List<Long> stageIds, Long labLeaderUserId);

    /**
     * Lab Leader approves order item with a selected coded blank and creates the ORIGINAL LensWare job (UC-LL-01).
     */
    ProductionJob approveAndCreateJob(Long orderItemId, String jobNo, Long blankId, Long routeId, List<Long> stageIds, Long labLeaderUserId);

    /**
     * Lấy danh mục tất cả công đoạn sản xuất để Lab Leader tích chọn.
     */
    List<vn.ipoms.entity.production.ProductionStage> getAllStages();

    /**
     * Create a REMAKE production job after Lab Disposition (UC-LL-04, UC-LL-08).
     */
    ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long labLeaderUserId);

    /**
     * Create a REMAKE production job with custom blank and route stages (UC-LL-04, UC-LL-08).
     */
    ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long blankId, List<Long> stageIds, Long labLeaderUserId);

    /**
     * Create a REMAKE production job for the specified eye scope (R / L / BOTH).
     * When {@code keepParentActive} is true, the parent job stays active so its remaining good eye can finish coating/QC2.
     */
    ProductionJob createRemakeJob(Long parentJobId, String jobNo, Long blankId, List<Long> stageIds, String eye, boolean keepParentActive, Long labLeaderUserId);

    /**
     * Get job details with route and approvals.
     */
    ProductionJob getJobDetail(Long jobId);

    /**
     * Get list of lenses for a job (R and L eyes).
     */
    List<JobLens> getJobLenses(Long jobId);

    /**
     * Get the 5-stage execution progress of a job (UC-LL-07).
     */
    List<StageExecution> getJobStageExecutions(Long jobId);

    /**
     * Query production jobs with filters and pagination (UC-LL-04, UC-LL-10).
     */
    Page<ProductionJob> searchJobs(Specification<ProductionJob> spec, Pageable pageable);
}
