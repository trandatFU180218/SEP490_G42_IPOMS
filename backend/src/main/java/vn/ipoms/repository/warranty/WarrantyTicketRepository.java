package vn.ipoms.repository.warranty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WarrantyTicketRepository extends JpaRepository<WarrantyTicket, Long>, JpaSpecificationExecutor<WarrantyTicket> {

    @EntityGraph(attributePaths = {"rxOrder.dealer", "rxOrder.branch", "createdBy"})
    Optional<WarrantyTicket> findByTicketCode(String ticketCode);

    @EntityGraph(attributePaths = {"rxOrder.dealer", "rxOrder.branch", "createdBy"})
    Optional<WarrantyTicket> findByRxOrderId(Long rxOrderId);

    boolean existsByRxOrderId(Long rxOrderId);

    List<WarrantyTicket> findByRxOrderIdIn(Collection<Long> rxOrderIds);

    @EntityGraph(attributePaths = {"rxOrder.dealer", "rxOrder.branch"})
    Optional<WarrantyTicket> findWithDetailsById(Long id);

    @Override
    @EntityGraph(attributePaths = {"rxOrder.dealer", "rxOrder.branch"})
    Page<WarrantyTicket> findAll(Specification<WarrantyTicket> spec, Pageable pageable);
}
