package vn.ipoms.service.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;

import java.util.List;

public interface DefectReportService {

    /**
     * Submit a defect report for a production job (QC or Worker) with eye scope ('R', 'L', 'BOTH').
     * Both Worker and QC reports go straight to Lab Leader (AWAITING_LAB_DECISION).
     */
    DefectReportResponse reportDefect(Long jobId, ReportDefectRequest request, List<MultipartFile> photos, Long currentUserId);

    /**
     * Query defect reports with filter criteria and pagination for Lab Leader disposition.
     */
    Page<DefectReportDetailResponse> getDefectReports(
            List<String> statusCodes, String decision, String keyword, Long jobId, Pageable pageable);

    /**
     * Get detail of a single defect report.
     */
    DefectReportDetailResponse getDefectReportDetail(Long id);

    /** One photo of a defect report (UC-QC-04); 404 when it does not belong to that report. */
    OrderPhotoFile getPhoto(Long reportId, Long photoId);
}
