# Portfolio Backend

Canonical domain language for portfolio content and its media representation.

## Language

**Sub-Service**:
A Service nested under a parent Service. In the public API, sub-services are embedded recursively inside their parent as `sub_services`.
_Avoid_: child service, nested service

**Service Tree**:
The hierarchical representation of Services returned by the public API, where each top-level Service contains its Sub-Services recursively.
_Avoid_: recursive service list, nested services

**Admin Service View**:
A flat, non-hierarchical list of all Services (including Sub-Services) returned exclusively to admins via `GET /services/overview`. Each item carries a compact parent reference instead of embedding children.
_Avoid_: flat service list, service flat list

**Image**:
The primary visual associated with an entity such as a Service or Project.
_Avoid_: imageUrl, primaryImageUrl

**Banner Image**:
A distinct wide/hero visual associated with an entity such as a Service or Project.
_Avoid_: bannerImageUrl

**Banner Removal**:
An explicit maintenance action that removes a Service's Banner Image and its associated Alt Text.
_Avoid_: implicit banner deletion

**Project Media Pair**:
A Project always has both an Image and a Banner Image; neither is optional in normal lifecycle operations.
_Avoid_: optional project banner, image-only project

**Service Optional Banner**:
A Service always has an Image, while its Banner Image is optional and may be explicitly removed.
_Avoid_: mandatory service banner

**Alt Text**:
Human-readable description of an image for accessibility and assistive technologies.
_Avoid_: caption

**Media File**:
An uploaded file stored in `MediaFiles`, owned by one Testimonial, Service or Project, with a media type (`IMAGE` or `BANNER`) and Alt Text. An owner has at most one Media File per media type. A Testimonial's avatar is its `IMAGE`.
_Avoid_: upload, attachment, image URL column

**Canonical Slug**:
The stable, human-readable URL identifier of a Project, Service or Tag (its `slug`), generated once from the title (or Tag name) on create: lowercased, diacritics folded to ASCII, every other run of characters turned into one hyphen, at most 80 characters, with a numeric suffix (`-2`, `-3`, ...) only when the readable base is already taken by the same kind of entity. It never changes, not even when the title is renamed. Public reads (`GET /projects/{slugOrId}`, `GET /services/{slugOrId}`, `GET /tags/{slugOrId}`) accept either the slug or the id; writes take the id. The backend publishes slugs; the frontend owns the URLs built from them.
_Avoid_: permalink, URL key, pretty id, regenerating the slug on rename

**Crawler Page**:
A minimal, script-free HTML page the backend renders for one Project or top-level Service at `/seo/projects/{slug}` or `/seo/services/{slug}`, with the head tags crawlers and link previews read (title, description, canonical, Open Graph, Twitter, JSON-LD) and the visible content. It exists because the Kobweb export cannot prerender dynamic routes; nginx sends crawler user agents on the frontend's `/projects/{slug}` and `/services/{slug}` to it, so its canonical URL is always the frontend URL. Looked up by Canonical Slug only; an unknown slug or a Sub-Service gives a `noindex` 404.
_Avoid_: SEO page, prerender, static snapshot

**Entity Sitemap**:
One of the two sitemaps the backend serves from the site root, `/sitemap-projects.xml` and `/sitemap-services.xml`, listing the frontend URL and `lastmod` date of every Project and every top-level Service (a Service's date includes its Sub-Services). The frontend's sitemap index lists them next to its own static sitemap.
_Avoid_: dynamic sitemap, backend sitemap
