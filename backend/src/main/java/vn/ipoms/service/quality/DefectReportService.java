package vn.ipoms.service.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;

import java.util.List;
import java.util.Map;

public interface DefectReportService {

    /**
     * Submit a defect report for a production job (QC or Worker) with eye scope ('R', 'L', 'BOTH').
     */
    DefectReportResponse reportDefect(Long jobId, Map<String, Object> body, List<MultipartFile> photos, Long currentUserId);

    /**
     * Query defect reports with filter criteria and pagination for Lab Leader disposition.
     */
    Page<DefectReportDetailResponse> getDefectReports(String statusCodes, String decision, String keyword, Long jobId, Pageable pageable);

    /**
     * Get detail of a single defect report.
     */
    DefectReportDetailResponse getDefectReportDetail(Long id);

    /**
     * Confirm a worker defect report by QC/Lab Leader.
     */
    DefectReportDetailResponse confirmDefect(Long id, Long currentUserId);

    /**
     * Dismiss a worker defect report.
     */
    DefectReportDetailResponse dismissDefect(Long id, Long currentUserId);
}
