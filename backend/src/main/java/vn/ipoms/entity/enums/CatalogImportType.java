package vn.ipoms.entity.enums;

/**
 * Values of catalog_import.import_type: lens catalog (FILE-01) or blank list (FILE-05); stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum CatalogImportType {
    LENS,
    BLANK
}
