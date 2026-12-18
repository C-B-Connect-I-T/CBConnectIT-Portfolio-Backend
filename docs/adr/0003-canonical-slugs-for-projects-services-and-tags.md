# Canonical Slugs for Projects, Services and Tags

Projects and Services get crawlable slug URLs in the frontend (Frontend #83), so the API gives every Project, Service and Tag a **Canonical Slug**: a `slug` column stored on the entity's own table with a unique index, generated once from the title (Tag: name) on create and never changed afterwards. Reads by path (`GET /projects/{slugOrId}`, `GET /services/{slugOrId}`, `GET /tags/{slugOrId}`) accept the slug or the id; writes keep taking the id. The rules mirror KlantenStop's company and category slugs: ASCII folding, a numeric suffix (`-2`, `-3`, ...) only on collision, at most 80 characters, immutable, uniqueness per entity type, and a typed fallback (`project`, `service`, `tag`) when a title leaves nothing usable. `overview` is reserved for Services because `GET /services/overview` is the Admin Service View (ADR-0002). Slug generation lives in one place (`utils/Slugs.kt`), which replaced the Slugify library Tags used before.

Migration V3 adds the column to Projects and Services, backfills existing rows in SQL (oldest row keeps the bare slug, ordered by `created_at` then `id`), then makes it NOT NULL and unique, so there is no window with missing slugs. Tags already had a unique slug from V1; their stored values are kept, only renames stopped changing them.

## Considered Options

- **Regenerate the slug when the title changes** — rejected: every rename would break shared and indexed links. A history of old slugs with redirects can come later if renames turn out to need it.
- **Slug-only reads** — rejected for now: the admin and existing links use ids, and the frontend's legacy `?projectId=` / `?serviceId=` links must keep resolving while it moves to slug URLs.
- **Separate `/by-slug/{slug}` routes** — rejected: one path that accepts both keeps the frontend's URL model simple. An identifier that parses as a UUID is tried as an id first and then as a slug, so a slug that happens to look like a UUID still resolves.
- **Backfill in Kotlin on startup** — rejected: keeping it in the Flyway migration means a failed backfill blocks startup instead of serving rows without slugs. SQL cannot fold every diacritic, so the MySQL backfill folds the common Latin ones and drops the rest; new rows always use the Kotlin rules.

## Consequences

`ProjectDto`, `ServiceDto` and `TagDto` carry a non-null `slug`, which the frontend has to mirror. Renaming an entity leaves its slug, so a slug can drift from its title; that is intended. A suffix is assigned per insert inside the create transaction, and the unique index catches the rare concurrent create with the same title as a failed create.
