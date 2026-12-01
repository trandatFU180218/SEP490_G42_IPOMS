ALTER TABLE color_feature
    ADD COLUMN is_photochromic TINYINT(1) NOT NULL DEFAULT 0;

UPDATE color_feature
SET is_photochromic = 1
WHERE LOWER(TRIM(name)) IN ('a-spin', 'trans', 'light adapt');
