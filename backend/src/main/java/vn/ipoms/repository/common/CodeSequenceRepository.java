package vn.ipoms.repository.common;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.common.CodeSequence;
import vn.ipoms.entity.common.CodeSequenceId;

public interface CodeSequenceRepository extends JpaRepository<CodeSequence, CodeSequenceId> {

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO code_sequence (code_type, period, last_seq) " +
            "VALUES (:codeType, :period, 1) " +
            "ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1)", nativeQuery = true)
    void incrementSequence(@Param("codeType") String codeType, @Param("period") String period);

    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    Long getLastInsertedId();
}
