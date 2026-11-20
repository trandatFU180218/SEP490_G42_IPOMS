package vn.ipoms.repository.quality;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.quality.DefectCode;

import java.util.List;
import java.util.Optional;

public interface DefectCodeRepository extends JpaRepository<DefectCode, Long> {

    @EntityGraph(attributePaths = {"defectGroup"})
    List<DefectCode> findByDefectGroupIdAndActiveTrue(Long defectGroupId);

    @EntityGraph(attributePaths = {"defectGroup"})
    List<DefectCode> findByDefectGroupId(Long defectGroupId);

    @EntityGraph(attributePaths = {"defectGroup"})
    Optional<DefectCode> findByCode(String code);

    @EntityGraph(attributePaths = {"defectGroup"})
    List<DefectCode> findByActiveTrue();

    @EntityGraph(attributePaths = {"defectGroup"})
    List<DefectCode> findAll();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
