package vn.ipoms.service.accountant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.junit.jupiter.api.Test;

import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.order.RxOrderSpecification;

/**
 * GBR-CM-23 / MSG-AC-05: a Sales sees the orders of the dealers currently assigned to them; the Sales in charge
 * recorded on the order does not decide access.
 */
class SalesOrderScopeTest {

    @Test
    @SuppressWarnings("unchecked")
    void salesScopeFollowsTheCurrentAssignmentNotTheOrderSales() {
        Root<RxOrder> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Subquery<Long> sub = mock(Subquery.class, RETURNS_DEEP_STUBS);
        Root<SalesAssignment> assignment = mock(Root.class, RETURNS_DEEP_STUBS);
        when(query.subquery(Long.class)).thenReturn(sub);
        when(sub.from(SalesAssignment.class)).thenReturn(assignment);

        RxOrderSpecification.salesUser(5L).toPredicate(root, query, cb);

        verify(sub).from(SalesAssignment.class);
        verify(assignment).get("endAt");
        verify(cb).isNull(any());
        verify(cb).exists(sub);
        verify(root, never()).get("salesEmployee");
    }
}
