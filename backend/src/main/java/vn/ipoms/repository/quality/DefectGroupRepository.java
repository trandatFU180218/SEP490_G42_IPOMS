package vn.ipoms.repository.quality;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.quality.DefectGroup;

import java.util.List;
import java.util.Optional;

public interface DefectGroupRepository extends JpaRepository<DefectGroup, Long> {

    Optional<DefectGroup> findByCode(String code);

    @EntityGraph(attributePaths = {"defectCodes"})
    List<DefectGroup> findAllByOrderByCodeAsc();
}
