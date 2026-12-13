package vn.ipoms.repository.common;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.common.Attachment;

import java.util.List;
import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByDeliveryId(Long deliveryId);

    List<Attachment> findByDeliveryIdInOrderByIdAsc(List<Long> deliveryIds);

    Optional<Attachment> findByIdAndDeliveryId(Long attachmentId, Long deliveryId);

    List<Attachment> findByDefectReportId(Long defectReportId);

    Optional<Attachment> findByIdAndDefectReportId(Long id, Long defectReportId);

    List<Attachment> findByWarrantyRequestId(Long warrantyRequestId);

    /** Finds a file only if it belongs to the specified warranty request. */
    Optional<Attachment> findByIdAndWarrantyRequestId(Long id, Long warrantyRequestId);

    List<Attachment> findByPaymentRequestId(Long paymentRequestId);

    Optional<Attachment> findByIdAndPaymentRequestId(Long id, Long paymentRequestId);

    List<Attachment> findByCreditRequestIdOrderByUploadedAtAsc(Long creditRequestId);

    Optional<Attachment> findByIdAndCreditRequestId(Long id, Long creditRequestId);

    Optional<Attachment> findFirstByDealerIdOrderByUploadedAtDesc(Long dealerId);

    /** Photos of an RX order, oldest first. */
    List<Attachment> findByRxOrderIdOrderByUploadedAtAsc(Long rxOrderId);

    /** One photo, only when it belongs to that order (no access to another order's file by id). */
    Optional<Attachment> findByIdAndRxOrderId(Long id, Long rxOrderId);
}
