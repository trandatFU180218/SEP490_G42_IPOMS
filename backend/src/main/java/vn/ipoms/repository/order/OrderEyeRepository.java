package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.order.OrderEye;

import java.util.List;
import java.util.Optional;

public interface OrderEyeRepository extends JpaRepository<OrderEye, Long> {

    List<OrderEye> findByOrderItemId(Long orderItemId);

    Optional<OrderEye> findByOrderItemIdAndSide(Long orderItemId, EyeSide side);
}
