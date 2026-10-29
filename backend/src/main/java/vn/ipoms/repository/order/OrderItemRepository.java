package vn.ipoms.repository.order;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.order.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    /**
     * Items (with their lens) of the orders on one list page. Loaded after the paged order
     * query because fetching a collection together with LIMIT would page in memory.
     */
    @Query("""
            select i
            from OrderItem i
            join fetch i.lens
            where i.rxOrder.id in :orderIds
            """)
    List<OrderItem> findWithLensByOrderIds(@Param("orderIds") Collection<Long> orderIds);
}
