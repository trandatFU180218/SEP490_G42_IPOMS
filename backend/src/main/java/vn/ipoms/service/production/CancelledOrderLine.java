package vn.ipoms.service.production;

import java.util.List;

import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.production.JobLens;

/**
 * An order line cancelled by the Lab Leader (UC-LL-08 Cancelled): a lens of its active job is CANCELLED, or no job is
 * active any more and a lens is CANCELLED. Such a line is never delivered (DR-13), does not hold back Success Delivery
 * (UC-CS-03) and is not covered by the warranty ticket.
 */
public final class CancelledOrderLine {

    private CancelledOrderLine() {
    }

    /** @param lenses every lens of the line, on all of its jobs */
    public static boolean isCancelled(List<JobLens> lenses) {
        List<JobLens> active = lenses.stream().filter(lens -> lens.getProductionJob().isJobActive()).toList();
        List<JobLens> considered = active.isEmpty() ? lenses : active;
        return considered.stream().anyMatch(lens -> lens.getLensStatus() == LensStatus.CANCELLED);
    }
}
