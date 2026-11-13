package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.CatalogImportType;

import java.time.LocalDateTime;

/**
 * One imported version of the lens catalog (FILE-01) or of the blank list and conversion table
 * (FILE-05). One current version per type (generated key in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "catalog_import", uniqueConstraints =
        @UniqueConstraint(name = "uq_catalog_import_version", columnNames = {"import_type", "version_no"}))
public class CatalogImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "import_type", nullable = false, length = 10)
    private CatalogImportType importType;

    @Column(name = "version_no", nullable = false)
    private Integer versionNo;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Builder.Default
    @Column(name = "row_count", nullable = false)
    private Integer rowCount = 0;

    @Builder.Default
    @Column(name = "rows_changed", nullable = false)
    private Integer rowsChanged = 0;

    @Builder.Default
    @Column(name = "is_current", nullable = false)
    private boolean current = false;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imported_by", nullable = false)
    private User importedBy;

    @CreationTimestamp
    @Column(name = "imported_at", nullable = false, updatable = false)
    private LocalDateTime importedAt;
}
