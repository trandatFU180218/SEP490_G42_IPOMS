package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobResponse;

import java.util.List;

public interface JobOperationService {

    Page<JobResponse> getJobs(
            String code,
            String keyword,
            List<Long> ids,
            List<String> statusCodes,
            List<String> displayStatuses,
            Long orderId,
            Pageable pageable);

    JobDetailResponse getJobDetail(Long id);

    JobResponse startJob(Long id, Long userId);

    JobResponse completeJob(Long id, Long userId);

    JobResponse qcPass(Long id, Long userId, QcJobPassRequest request);

    List<JobResponse> batchStart(BatchStartRequest request, Long userId);

    List<JobResponse> batchComplete(BatchCompleteRequest request, Long userId);
}
