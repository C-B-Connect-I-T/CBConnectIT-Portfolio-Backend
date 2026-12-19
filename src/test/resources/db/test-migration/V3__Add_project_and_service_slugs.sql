-- =============================================
-- Canonical Slugs for Projects and Services (#66, ADR-0003)
-- Target: SQLite (test environment)
--
-- Same schema as the MySQL migration. SQLite has no REGEXP_REPLACE and cannot add a NOT NULL column without a
-- default, so the column gets DEFAULT '' and the backfill uses a REPLACE chain for the usual separators.
-- =============================================

-- =============================================
-- Projects
-- =============================================
ALTER TABLE Projects ADD COLUMN slug VARCHAR(80) NOT NULL DEFAULT '';

UPDATE Projects
SET slug = TRIM(SUBSTR(TRIM(LOWER(
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        TRIM(title),
        ' ', '-'), '.', '-'), ',', '-'), '(', ''), ')', ''), '&', '-'), '/', '-'), '''', ''), ':', '-'), '--', '-')
), '-'), 1, 80), '-');

UPDATE Projects SET slug = 'project' WHERE slug = '';

-- Resolve collisions: the oldest row keeps the bare slug, the others get -2, -3, ...
UPDATE Projects
SET slug = ranked.resolved_slug
FROM (
    SELECT
        id,
        RTRIM(SUBSTR(slug, 1, 80 - 1 - LENGTH(CAST(rn AS TEXT))), '-') || '-' || CAST(rn AS TEXT) AS resolved_slug
    FROM (
        SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
        FROM Projects
    )
    WHERE rn > 1
) AS ranked
WHERE Projects.id = ranked.id;

-- Second pass for the rare case where a suffixed slug equals an existing one (e.g. a title ending in " 2")
UPDATE Projects
SET slug = ranked.resolved_slug
FROM (
    SELECT
        id,
        RTRIM(SUBSTR(slug, 1, 80 - 1 - LENGTH(CAST(rn AS TEXT))), '-') || '-' || CAST(rn AS TEXT) AS resolved_slug
    FROM (
        SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
        FROM Projects
    )
    WHERE rn > 1
) AS ranked
WHERE Projects.id = ranked.id;

CREATE UNIQUE INDEX uq_Projects_slug ON Projects (slug);

-- =============================================
-- Services ('overview' is reserved: GET /services/overview is the Admin Service View)
-- =============================================
ALTER TABLE Services ADD COLUMN slug VARCHAR(80) NOT NULL DEFAULT '';

UPDATE Services
SET slug = TRIM(SUBSTR(TRIM(LOWER(
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        TRIM(title),
        ' ', '-'), '.', '-'), ',', '-'), '(', ''), ')', ''), '&', '-'), '/', '-'), '''', ''), ':', '-'), '--', '-')
), '-'), 1, 80), '-');

UPDATE Services SET slug = 'service' WHERE slug = '' OR slug = 'overview';

-- Resolve collisions: the oldest row keeps the bare slug, the others get -2, -3, ...
UPDATE Services
SET slug = ranked.resolved_slug
FROM (
    SELECT
        id,
        RTRIM(SUBSTR(slug, 1, 80 - 1 - LENGTH(CAST(rn AS TEXT))), '-') || '-' || CAST(rn AS TEXT) AS resolved_slug
    FROM (
        SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
        FROM Services
    )
    WHERE rn > 1
) AS ranked
WHERE Services.id = ranked.id;

-- Second pass for the rare case where a suffixed slug equals an existing one (e.g. a title ending in " 2")
UPDATE Services
SET slug = ranked.resolved_slug
FROM (
    SELECT
        id,
        RTRIM(SUBSTR(slug, 1, 80 - 1 - LENGTH(CAST(rn AS TEXT))), '-') || '-' || CAST(rn AS TEXT) AS resolved_slug
    FROM (
        SELECT id, slug, ROW_NUMBER() OVER (PARTITION BY slug ORDER BY created_at, id) AS rn
        FROM Services
    )
    WHERE rn > 1
) AS ranked
WHERE Services.id = ranked.id;

CREATE UNIQUE INDEX uq_Services_slug ON Services (slug);
