package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.response.production.ProcessLogResponse;

import java.time.LocalDate;

public interface ProcessLogService {

    Page<ProcessLogResponse> getProcessLogs(
            Boolean fastOnly,
            Long employeeId,
            Long jobId,
            LocalDate from,
            LocalDate to,
            Pageable pageable);
}
