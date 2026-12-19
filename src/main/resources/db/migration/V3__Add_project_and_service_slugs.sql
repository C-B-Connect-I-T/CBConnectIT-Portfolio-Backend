-- =============================================
-- Canonical Slugs for Projects and Services (#66, ADR-0003)
-- Target: MySQL 8.0+
--
-- Adds a slug column, backfills every existing row from its title, resolves collisions with a numeric
-- suffix (oldest row keeps the bare slug), then makes the column NOT NULL and unique. New rows get their slug
-- from the application (utils/Slugs.kt), which folds every diacritic; this backfill folds the common Latin
-- ones and drops the rest.
--
-- Tags already have a unique slug column (V1); their existing values are kept as they are.
-- =============================================

-- =============================================
-- Projects
-- =============================================
ALTER TABLE Projects ADD COLUMN slug VARCHAR(80) NULL DEFAULT NULL;

UPDATE Projects
SET slug = TRIM(BOTH '-' FROM LEFT(
    TRIM(BOTH '-' FROM REGEXP_REPLACE(
        REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(
            LOWER(TRIM(title)),
            '[àáâãäå]', 'a'), '[èéêë]', 'e'), '[ìíîï]', 'i'), '[òóôõöø]', 'o'), '[ùúûü]', 'u'), '[ýÿ]', 'y'), 'ç', 'c'),
        '[^a-z0-9]+', '-')),
    80));

UPDATE Projects SET slug = 'project' WHERE slug IS NULL OR slug = '';

-- Resolve collisions: the oldest row keeps the bare slug, the others get -2, -3, ...
CREATE TEMPORARY TABLE tmp_project_slug_dedup AS
SELECT
    id,
    CASE
        WHEN rn = 1 THEN slug
        ELSE CONCAT(TRIM(TRAILING '-' FROM LEFT(slug, 80 - 1 - LENGTH(CAST(rn AS CHAR)))), '-', rn)
    END AS resolved_slug
FROM (
    SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
    FROM Projects
) ranked;

UPDATE Projects p
    INNER JOIN tmp_project_slug_dedup d ON p.id = d.id
SET p.slug = d.resolved_slug;

DROP TEMPORARY TABLE tmp_project_slug_dedup;

-- Second pass for the rare case where a suffixed slug equals an existing one (e.g. a title ending in " 2")
CREATE TEMPORARY TABLE tmp_project_slug_dedup AS
SELECT
    id,
    CASE
        WHEN rn = 1 THEN slug
        ELSE CONCAT(TRIM(TRAILING '-' FROM LEFT(slug, 80 - 1 - LENGTH(CAST(rn AS CHAR)))), '-', rn)
    END AS resolved_slug
FROM (
    SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
    FROM Projects
) ranked;

UPDATE Projects p
    INNER JOIN tmp_project_slug_dedup d ON p.id = d.id
SET p.slug = d.resolved_slug;

DROP TEMPORARY TABLE tmp_project_slug_dedup;

ALTER TABLE Projects MODIFY COLUMN slug VARCHAR(80) NOT NULL;
CREATE UNIQUE INDEX uq_Projects_slug ON Projects (slug);

-- =============================================
-- Services ('overview' is reserved: GET /services/overview is the Admin Service View)
-- =============================================
ALTER TABLE Services ADD COLUMN slug VARCHAR(80) NULL DEFAULT NULL;

UPDATE Services
SET slug = TRIM(BOTH '-' FROM LEFT(
    TRIM(BOTH '-' FROM REGEXP_REPLACE(
        REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(
            LOWER(TRIM(title)),
            '[àáâãäå]', 'a'), '[èéêë]', 'e'), '[ìíîï]', 'i'), '[òóôõöø]', 'o'), '[ùúûü]', 'u'), '[ýÿ]', 'y'), 'ç', 'c'),
        '[^a-z0-9]+', '-')),
    80));

UPDATE Services SET slug = 'service' WHERE slug IS NULL OR slug = '' OR slug = 'overview';

-- Resolve collisions: the oldest row keeps the bare slug, the others get -2, -3, ...
CREATE TEMPORARY TABLE tmp_service_slug_dedup AS
SELECT
    id,
    CASE
        WHEN rn = 1 THEN slug
        ELSE CONCAT(TRIM(TRAILING '-' FROM LEFT(slug, 80 - 1 - LENGTH(CAST(rn AS CHAR)))), '-', rn)
    END AS resolved_slug
FROM (
    SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
    FROM Services
) ranked;

UPDATE Services s
    INNER JOIN tmp_service_slug_dedup d ON s.id = d.id
SET s.slug = d.resolved_slug;

DROP TEMPORARY TABLE tmp_service_slug_dedup;

-- Second pass for the rare case where a suffixed slug equals an existing one (e.g. a title ending in " 2")
CREATE TEMPORARY TABLE tmp_service_slug_dedup AS
SELECT
    id,
    CASE
        WHEN rn = 1 THEN slug
        ELSE CONCAT(TRIM(TRAILING '-' FROM LEFT(slug, 80 - 1 - LENGTH(CAST(rn AS CHAR)))), '-', rn)
    END AS resolved_slug
FROM (
    SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
    FROM Services
) ranked;

UPDATE Services s
    INNER JOIN tmp_service_slug_dedup d ON s.id = d.id
SET s.slug = d.resolved_slug;

DROP TEMPORARY TABLE tmp_service_slug_dedup;

ALTER TABLE Services MODIFY COLUMN slug VARCHAR(80) NOT NULL;
CREATE UNIQUE INDEX uq_Services_slug ON Services (slug);
