package vn.ipoms.repository.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.finance.CreditTransaction;

public interface CreditTransactionRepository extends JpaRepository<CreditTransaction, Long> {
}
