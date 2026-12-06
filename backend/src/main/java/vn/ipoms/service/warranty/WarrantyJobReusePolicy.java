package vn.ipoms.service.warranty;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Objects;

import vn.ipoms.entity.production.ProductionJob;

/**
 * JOB number of a warranty "-BH" order (file 00 §5, update 03/12/2026): within {@link #REUSE_DAYS} days of the original
 * JOB date the order keeps the old JOB number; after that the Lab Leader enters a new LensWare JOB number, and the
 * specifications (blank, base, dia, stages) are still copied from the original JOB. Same window as the FE
 * {@code REWORK_REUSE_ORIGINAL_DAYS} (warranty "jobRecordedAt").
 */
public final class WarrantyJobReusePolicy {

    /** "1 tháng" counted as 30 days (day difference ≤ 30), as on the FE. */
    public static final int REUSE_DAYS = 30;

    private WarrantyJobReusePolicy() {
    }

    /** The old JOB number may be kept when the original JOB was recorded at most {@link #REUSE_DAYS} days before today. */
    public static boolean canKeepJobNumber(LocalDateTime originalJobDate, LocalDate today) {
        if (originalJobDate == null || today == null) {
            return false;
        }
        return ChronoUnit.DAYS.between(originalJobDate.toLocalDate(), today) <= REUSE_DAYS;
    }

    /**
     * Date of the original JOB of the lens: the earliest JOB recorded on the original order item (not a remake on a
     * "-BH" order). Null when the item has no recorded JOB.
     */
    public static LocalDateTime originalJobDate(Collection<ProductionJob> lineage, Long originalItemId) {
        return lineage.stream()
                .filter(job -> job.getOrderItem() != null && Objects.equals(job.getOrderItem().getId(), originalItemId))
                .map(ProductionJob::getApprovedAt)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }
}
