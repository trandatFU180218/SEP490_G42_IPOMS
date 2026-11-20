package vn.ipoms.repository.account;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.AuthEvent;

public interface AuthEventRepository extends JpaRepository<AuthEvent, Long> { }
