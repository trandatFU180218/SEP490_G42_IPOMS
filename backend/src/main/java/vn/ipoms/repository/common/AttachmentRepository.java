package vn.ipoms.repository.common;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.common.Attachment;

import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByDeliveryId(Long deliveryId);

    List<Attachment> findByDefectReportId(Long defectReportId);

    List<Attachment> findByWarrantyRequestId(Long warrantyRequestId);

    List<Attachment> findByPaymentRequestId(Long paymentRequestId);
}
