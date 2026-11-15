package vn.ipoms.repository.common;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.common.CodeSequence;
import vn.ipoms.entity.common.CodeSequenceId;

public interface CodeSequenceRepository extends JpaRepository<CodeSequence, CodeSequenceId> {

    /**
     * Counter row of one code type and period, locked with SELECT ... FOR UPDATE so two
     * transactions never take the same seq (docs/code-rules.md, section 3).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CodeSequence c where c.id = :id")
    Optional<CodeSequence> findForUpdate(@Param("id") CodeSequenceId id);
}
