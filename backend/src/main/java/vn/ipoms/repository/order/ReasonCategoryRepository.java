package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.ReasonCategory;

import java.util.List;

public interface ReasonCategoryRepository extends JpaRepository<ReasonCategory, Long> {

    List<ReasonCategory> findAllByOrderByIdAsc();
}
