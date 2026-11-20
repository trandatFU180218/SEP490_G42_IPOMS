package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.CatalogImport;
import vn.ipoms.entity.enums.CatalogImportType;

import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;

public interface CatalogImportRepository extends JpaRepository<CatalogImport, Long> {

    Optional<CatalogImport> findByImportTypeAndCurrentTrue(CatalogImportType importType);

    Optional<CatalogImport> findTopByImportTypeOrderByVersionNoDesc(CatalogImportType importType);

    @EntityGraph(attributePaths = "importedBy")
    List<CatalogImport> findAllByImportTypeOrderByVersionNoDesc(CatalogImportType importType);

    @EntityGraph(attributePaths = "importedBy")
    Optional<CatalogImport> findByIdAndImportType(Long id, CatalogImportType importType);
}
