package vn.ipoms.repository.order;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.order.OrderCodeSequence;

public interface OrderCodeSequenceRepository extends JpaRepository<OrderCodeSequence, String> {

    /**
     * Locks the sequence row of the month until the transaction ends, so two orders submitted
     * at the same time cannot get the same number (GBR-CM-16).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OrderCodeSequence s where s.period = :period")
    Optional<OrderCodeSequence> findByPeriodForUpdate(@Param("period") String period);
}
