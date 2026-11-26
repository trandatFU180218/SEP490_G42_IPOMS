package vn.ipoms.repository.finance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;

import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.entity.finance.PaymentRequest;

/**
 * UC-AC-08 / GBR-AC-10: the Accountant (and dealer) date filter is the evidence date, whole days in Vietnam time;
 * transfer_date is no longer read (GBR-SL-21: the evidence is only files).
 */
class PaymentRequestEvidenceDateFilterTest {

    @Test
    @SuppressWarnings("unchecked")
    void accountantDateFilterUsesEvidenceSubmittedAtForWholeDays() {
        PaymentRequestFilter filter = new PaymentRequestFilter();
        filter.setFromDate(LocalDate.of(2026, 11, 1));
        filter.setToDate(LocalDate.of(2026, 11, 30));
        Root<PaymentRequest> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Path<LocalDateTime> evidenceAt = mock(Path.class);
        org.mockito.Mockito.<Path<Object>>when(root.get("evidenceSubmittedAt")).thenReturn((Path<Object>) (Path<?>) evidenceAt);

        PaymentRequestSpecification.from(filter, false).toPredicate(root, query, cb);

        verify(cb).greaterThanOrEqualTo(evidenceAt, LocalDateTime.of(2026, 11, 1, 0, 0));
        verify(cb).lessThan(evidenceAt, LocalDateTime.of(2026, 12, 1, 0, 0));
        verify(root, never()).get("transferDate");
        verify(cb, never()).lessThanOrEqualTo(any(Path.class), eq(LocalDate.of(2026, 11, 30)));
    }
}
