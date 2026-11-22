package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobResponse;

import java.util.List;
import java.util.Map;

public interface JobOperationService {

    Page<JobResponse> getJobs(
            String code,
            String keyword,
            String ids,
            String statusCodes,
            String displayStatuses,
            Long orderId,
            Pageable pageable);

    JobDetailResponse getJobDetail(Long id);

    JobResponse startJob(Long id, Long userId);

    JobResponse completeJob(Long id, Long userId);

    JobResponse qcPass(Long id, Long userId, Map<String, Object> body);

    List<JobResponse> batchStart(BatchStartRequest request, Long userId);

    List<JobResponse> batchComplete(BatchCompleteRequest request, Long userId);
}
