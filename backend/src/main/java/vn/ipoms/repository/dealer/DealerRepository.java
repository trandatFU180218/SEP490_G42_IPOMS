package vn.ipoms.repository.dealer;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.dealer.Dealer;

public interface DealerRepository extends JpaRepository<Dealer, Long> {
}
