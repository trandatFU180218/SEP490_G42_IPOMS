package vn.ipoms.repository.common;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.common.Attachment;

import java.util.List;
import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByDeliveryId(Long deliveryId);

    List<Attachment> findByDefectReportId(Long defectReportId);

    List<Attachment> findByWarrantyRequestId(Long warrantyRequestId);

    List<Attachment> findByPaymentRequestId(Long paymentRequestId);

    /** Photos of an RX order, oldest first. */
    List<Attachment> findByRxOrderIdOrderByUploadedAtAsc(Long rxOrderId);

    /** One photo, only when it belongs to that order (no access to another order's file by id). */
    Optional<Attachment> findByIdAndRxOrderId(Long id, Long rxOrderId);
}
