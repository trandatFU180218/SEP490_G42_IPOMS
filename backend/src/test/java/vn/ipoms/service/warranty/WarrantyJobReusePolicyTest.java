package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.production.ProductionJob;

/** File 00 §5 (03/12/2026): the old JOB number is kept within 30 days of the original JOB, a new one after that. */
class WarrantyJobReusePolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 3);
    private static final long ORIGINAL_ITEM = 100L;

    @Test
    void keepsTheJobNumberUpToThirtyDays() {
        assertThat(WarrantyJobReusePolicy.canKeepJobNumber(TODAY.atTime(9, 0), TODAY)).as("same day").isTrue();
        assertThat(WarrantyJobReusePolicy.canKeepJobNumber(TODAY.minusDays(30).atTime(23, 59), TODAY)).as("day 30").isTrue();
    }

    @Test
    void needsANewJobNumberAfterThirtyDays() {
        assertThat(WarrantyJobReusePolicy.canKeepJobNumber(TODAY.minusDays(31).atTime(0, 0), TODAY)).as("day 31").isFalse();
        assertThat(WarrantyJobReusePolicy.canKeepJobNumber(null, TODAY)).as("no recorded JOB").isFalse();
    }

    @Test
    void originalJobDateIsTheEarliestJobOnTheOriginalItem() {
        LocalDateTime first = LocalDateTime.of(2026, 10, 1, 8, 0);
        List<ProductionJob> lineage = List.of(
                job(200L, LocalDateTime.of(2026, 11, 20, 8, 0)),   // remake on a "-BH" order
                job(ORIGINAL_ITEM, LocalDateTime.of(2026, 10, 5, 8, 0)),
                job(ORIGINAL_ITEM, first),
                job(ORIGINAL_ITEM, null));

        assertThat(WarrantyJobReusePolicy.originalJobDate(lineage, ORIGINAL_ITEM)).isEqualTo(first);
        assertThat(WarrantyJobReusePolicy.originalJobDate(List.of(), ORIGINAL_ITEM)).isNull();
    }

    private static ProductionJob job(long itemId, LocalDateTime approvedAt) {
        ProductionJob job = new ProductionJob();
        job.setOrderItem(OrderItem.builder().id(itemId).build());
        job.setApprovedAt(approvedAt);
        return job;
    }
}
