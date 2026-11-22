package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.response.production.ProcessLogResponse;

public interface ProcessLogService {

    Page<ProcessLogResponse> getProcessLogs(
            Boolean fastOnly,
            Long employeeId,
            Long jobId,
            String from,
            String to,
            Pageable pageable);
}
