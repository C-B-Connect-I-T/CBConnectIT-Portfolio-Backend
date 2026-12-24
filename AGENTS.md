# AGENTS.md - Portfolio Backend

Instructions for anyone, human or AI coding assistant, working in this repository. This file is the single
source of truth: tool-specific files such as `.github/copilot-instructions.md` only point back here.

## What this is

The REST API behind the C.B. Connect I.T. website ([cb-connect-it.com](https://cb-connect-it.com)).
Repository `C-B-Connect-I-T/CBConnectIT-Portfolio-Backend`. It stores the portfolio content (services,
projects, tags, links, companies, job positions, experiences, testimonials and their media files) and the
admin users who manage it. The Kobweb frontend in the sibling repo `C-B-Connect-I-T/CBConnectIT-Portfolio-Frontend`
(`../Portfolio-Frontend` locally) is its main client.

## Where the plan lives

- **Issues and milestones on GitHub** hold the work: see the
  [milestones](https://github.com/C-B-Connect-I-T/CBConnectIT-Portfolio-Backend/milestones) for what is open and in
  what order, then the issue itself.
- [`CONTEXT.md`](CONTEXT.md): the domain glossary. Use its terms; avoid the synonyms it lists.
- [`docs/adr/`](docs/adr/): ADR-0001 (Service and Project media in MediaFiles), ADR-0002 (admin Service overview
  route), ADR-0003 (Canonical Slugs for Projects, Services and Tags). Flag it explicitly if a change contradicts one.
- [`docs/postman/`](docs/postman/): a Postman collection of the API.
- [`README.md`](README.md): what the project is and how to run it.

If an issue and the code disagree in a way that matters, ask before building.

## Tech stack

- **Ktor 3.6** on Netty, Kotlin 2.3 (JVM), JDK 21. Versions live in `gradle/libs.versions.toml`; Gradle 9.7.1,
  kept in step with KlantenStop's backend. `gradle/gradle-daemon-jvm.properties` and `jvmToolchain(21)` make
  Gradle use (or download) a JDK 21 whatever your `JAVA_HOME` is, so no `org.gradle.java.home` pin is needed.
- **Exposed** 0.61 (DSL, not the DAO framework) on **MySQL** in every environment, **SQLite** in tests.
- **Flyway** for schema migrations, **Koin** for dependency injection, **kotlinx.serialization** for JSON.
- **JWT** (auth0 java-jwt via `ktor-server-auth-jwt`) for access and refresh tokens, **jBCrypt** for passwords.
- **Tests:** JUnit 5, MockK, AssertJ (being replaced with `kotlin.test`, #68), `ktor-server-test-host`.
- **Detekt** 1.23.8 with the formatting rule set, configured in `config/detekt/detekt.yml`, baseline in
  `detekt-baseline.xml`.

## Project layout

```
src/main/kotlin/com/cbconnectit/
  Application.kt          main() on port 8080 and Application.module(): plugin order
  plugins/                HTTP (CORS), Koin, Databases (Flyway, connect, dbTransactionalQuery), Monitoring,
                          Serialization, StatusPages (ApiException types), Security (JWT strategies), Routing
  modules/<feature>/      <Feature>Controller.kt (interface + Impl) and <Feature>Routing.kt per feature:
                          auth, users, tags, links, services, projects, jobPositions, companies,
                          testimonials, experiences, mediafile, plus sitemap and seo (no DAO of their own)
  data/database/tables/   Exposed table objects (and Constants: text sizes, trusted web origins, header names)
  data/database/dao/      <Feature>DaoImpl implementing domain/interfaces/I<Feature>Dao
  data/dto/requests|responses/  Insert*/Update*/*Dto request and response classes
  domain/models/          Domain models with toDto() mappers, Environment (env vars)
  domain/interfaces/      DAO interfaces
  services/               MediaStorageService (local uploads/), seeders/AdminSeeder
  utils/                  Call extensions (auth user, id params), MultiPartUtils, TableExtensions,
                          FileValidationUtils, PasswordManager, ParamConstants, Slugs, Markup (escaping),
                          SiteUrls (public frontend URLs from CLIENT_URL)
src/main/resources/       db/migration (MySQL, Flyway), openapi/documentation.yaml, logback.xml
src/test/kotlin/.../      auth/, controllers/ (MockK), dao/ (SQLite), routing/ (test host), instrumentation/
                          (test fixtures per entity)
src/test/resources/       db/test-migration (the SQLite twins of the migrations)
```

## Architecture rules

1. **Controller → DAO → Exposed.** Routes parse the request and call a controller; controllers hold the
   business rules and run DAOs inside a transaction; DAOs only query. Routes don't touch DAOs or tables.
2. **Plugin order is load-bearing** (`Application.module()`): HTTP, Koin, Database, Monitoring,
   Serialization, StatusPages, Security, Routing. Serialization and StatusPages must come before Security and
   Routing, or errors from authentication stop being turned into JSON.
3. **Always use `dbTransactionalQuery { }`** (`plugins/Databases.kt`) for database work from suspend code. Never
   call `transaction { }` directly in a suspend function, and don't nest `dbTransactionalQuery` calls.
4. **Errors are `ApiException`s** (`plugins/statuspages/GeneralStatusPages.kt`): throw `ErrorNotFound`,
   `ErrorInvalidParameters`, `ErrorMissingRequiredMedia` and friends, or add a new object there. Never throw a
   generic `Exception`. The response shape `{ "error": "snake_case_code", "error_description": "..." }`
   (`ErrorResponse`) is parsed by the frontend: keep it stable.
5. **Validate request DTOs** with an `isValid` property where a DTO has rules, and throw
   `ErrorInvalidParameters` in the controller when it fails. Use `call.receiveOrRespondWithError<T>()` to read
   JSON bodies.
6. **Register everything in Koin** (`plugins/Koin.kt`): `singleOf(::XControllerImpl) { bind<XController>() }`
   in `controllerModule()`, `singleOf(::XDaoImpl) { bind<IXDao>() }` in `daoModule()`. Routing gets
   controllers with `inject` in `plugins/Routing.kt`.
7. **Flyway migrations are the schema's source of truth.** Tables in `data/database/tables` mirror them. Every
   new `V{N}__*.sql` in `src/main/resources/db/migration/` (MySQL) needs a SQLite twin with the same name in
   `src/test/resources/db/test-migration/`, or DAO tests run against a different schema. Never edit a
   migration that has been released; add a new one.
8. **Media goes through `MediaFiles`** (ADR-0001). Uploads arrive as multipart: a JSON `payload` part plus file
   parts, read with `MultiPartUtils` (`toParts()`, `getFile`, `getPayload`). An owner has at most one file per
   media type (unique `owner_id, owner_type, media_type`). A Project needs both `IMAGE` and `BANNER`; a Service
   needs `IMAGE` and may drop its `BANNER` (`removeBannerImage`). Load media in the same query with
   `leftJoinMediaFiles()` (`utils/TableExtensions.kt`). Files are stored by `MediaStorageService` under
   `uploads/` and served at `/api/uploads/*`.
9. **DTOs are mirrored by hand in the frontend** (`data/src/commonMain` there). A contract change needs a change
   in both repos, plus the API docs (see below).
10. **Passwords never leave the backend.** Hash with `PasswordManager` (jBCrypt), and don't return password
    fields in any DTO.

## Authentication

- **Two JWT strategies** (`plugins/Security.kt`): the default `authenticate { }` accepts any logged-in user;
  `authenticate(ADMIN_AUTHENTICATE_KEY) { }` requires the `Admin` role and answers **403**
  (`ErrorUnauthorized`) for a logged-in non-admin, 401 for no or a bad token. Roles are `User` and `Admin`.
  Only admins can create users, so content writes (default strategy) are limited to accounts an admin made;
  user management, media files and `GET /services/overview` are admin-only.
- **Origin-based dual auth (security-critical).** A request is a trusted web client only when it sends
  `X-Client-Type: web` **and** its `Origin` (or `Referer`) is in `Constants.trustedWebOrigins`
  (`modules/auth/AuthClientTrust.kt`). Trusted web clients authenticate with HTTP-only cookies only and their
  `Authorization` header is ignored; everyone else must use `Authorization: Bearer` and cookies are ignored
  (`setupAuthentication` in `modules/auth/AuthValidator.kt`). This keeps tokens out of reach of page scripts.
- **Tokens:** access tokens live 15 minutes, refresh tokens 30 days (`JwtConfig`); only `token_type: Access`
  is accepted on API routes. `/api/oauth/token` and `/api/oauth/refresh` set the cookies for web clients and
  also return the tokens in the body for API clients; `/api/oauth/logout` clears them. Refresh tokens are not
  stored or revoked server-side yet (#65).
- **CORS** (`plugins/HTTP.kt`) allows exactly `Constants.trustedWebOrigins` with credentials. The list must match
  the frontend's hosts per environment and its dev port (8081).

## API surface (`plugins/Routing.kt`)

| Prefix | Contents |
|---|---|
| `/api/oauth/*` | `token`, `refresh`, `status`, `logout` |
| `/api/v1/*` | `users` (incl. `me`, `me/password`), `tags`, `links`, `services` (incl. admin `overview`), `projects`, `job_positions`, `companies`, `testimonials`, `experiences`, `media-files` |
| `/api/uploads/*` | Uploaded media files, served from `uploads/` |
| `/sitemap-projects.xml`, `/sitemap-services.xml` | Sitemaps of the frontend's `/projects/{slug}` and `/services/{slug}` URLs (top-level Services only), at the root because a sitemap may only list URLs at or below its own path |
| `/seo/projects/{slug}`, `/seo/services/{slug}` | Crawler Pages: server-rendered HTML for crawlers, 404 for an unknown slug or a Sub-Service |

The sitemaps and Crawler Pages are not under `/api`: on the real hosts nginx proxies the two sitemap paths to the
backend and sends crawler user agents on `/projects/{slug}` and `/services/{slug}` to `/seo/...`; everyone else
gets the frontend. That routing lives in the `DigitalOcean-Docker-stuff` repo
(`infrastructure/nginx/conf.d/cb-connect-it.conf`) and is copied to the droplet by hand. Both build their URLs
from `CLIENT_URL`, so a change to the frontend's URL model needs a change here too.

Reads are public; writes need authentication as described above. `GET /projects/{id}`, `/services/{id}` and
`/tags/{id}` also accept the entity's Canonical Slug (ADR-0003); writes take the id. Public `GET /api/v1/services` returns the
Service Tree; admins use `GET /api/v1/services/overview` for the flat Admin Service View (ADR-0002).

**API docs:** `src/main/resources/openapi/documentation.yaml` is still the Ktor template stub and is not served;
the Postman collection in `docs/postman/` is the most complete description today. When you change an endpoint,
update the Postman collection, and the OpenAPI spec once it is filled in.

## Adding a new feature

1. Request DTOs in `data/dto/requests/<feature>/` (`InsertNew*`, `Update*`, `isValid` where needed) and a
   response `*Dto`.
2. Domain model in `domain/models/<feature>/` with a `toDto()` extension.
3. Migration `V{N}__<description>.sql` (MySQL) plus its SQLite twin, then the table object in
   `data/database/tables/`.
4. DAO interface `domain/interfaces/I<Feature>Dao.kt` and `data/database/dao/<Feature>DaoImpl.kt`.
5. Controller (interface + `Impl` in one file) and `<feature>Routing(...)` in `modules/<feature>/`.
6. Register controller and DAO in `plugins/Koin.kt`, and the routing in `plugins/Routing.kt`.
7. Tests: DAO (`BaseDaoTest`), controller (MockK), routing (`BaseRoutingTest`), with fixtures in
   `instrumentation/`.
8. Update the Postman collection, the frontend DTOs and `CONTEXT.md` if you introduce a domain term.

## Build, test and check

```sh
./gradlew run          # start on http://localhost:8080 (needs the environment variables below)
./gradlew test         # all tests, what CI runs
./gradlew detekt       # lint, what CI runs (maxIssues: 0)
./gradlew build        # compile, test and package (the Dockerfile runs it with -x test)
```

- Run `./gradlew test` and `./gradlew detekt` before handing work over; CI
  (`.github/workflows/pull-request.yml`) runs both on every pull request.
- Fix Detekt findings; don't add them to the baseline or suppress them to get green.
- **DAO tests** extend `BaseDaoTest`: Flyway cleans and migrates a file-based SQLite database
  (`build/test-portfolio.db`) from `db/test-migration` once per test class, and each test rolls back.
- **Controller tests** extend `BaseControllerTest` and mock DAOs with MockK.
- **Routing tests** extend `BaseRoutingTest` and run routes in Ktor's test host with mocked controllers.
- Every change to a controller rule, a route or a DAO query needs a test at that layer.

## Environment variables

There are no config files: `domain/models/Environment.kt` reads everything from the environment, and Jenkins
passes an env file per environment.

| Variable | Use |
|---|---|
| `DATABASE_URL` | JDBC URL, for example `jdbc:mysql://localhost:3306/portfolio` |
| `DATABASE_USERNAME`, `DATABASE_PASSWORD` | Database credentials |
| `JWT_SECRET` | Signs access and refresh tokens |
| `ADMIN_SEED_EMAIL`, `ADMIN_SEED_PASSWORD` | The admin user `AdminSeeder` creates on startup when missing |
| `CLIENT_URL` | Public site URL, for example `https://cb-connect-it.com`; used to build media file URLs and the URLs in sitemaps and Crawler Pages |

Never commit real values. `.env*` files are git-ignored.

## Deployment

Jenkins builds the Docker image (multi-stage `Dockerfile`: a Gradle wrapper build on Temurin 21, then a Corretto 21 runtime) on the
server and runs it with the environment's env file and a mounted `uploads/` volume.

| Environment | URL | Trigger | Port |
|---|---|---|---|
| develop | https://dev.cb-connect-it.com | Merge to `main` | 2025 |
| staging | https://stag.cb-connect-it.com | Tag `staging-vX.Y.Z` | 2026 |
| production | https://cb-connect-it.com | Tag `vX.Y.Z` | 2027 |

Any other branch builds nothing. An unknown tag fails the build. Jenkins doesn't run the tests or Detekt as separate
steps: GitHub does, on every pull request.

`ci/deploy.sh` does the deploy. It keeps the previous container until the new one answers on `/api/v1/tags` (which
reads from the database). When it doesn't answer, the script puts the previous version back and the build fails.

Flyway migrates the database on startup, so a release with a migration changes the schema as soon as it
starts, and **putting the previous version back does not undo that**. Write migrations the version before can live
with: add a column first, and drop the old one in a later release.

When a migration fails, the previous version keeps running, but Flyway remembers the failure: even a fixed version
won't start before you undo what the migration did halfway and delete its row (`success = 0`) from
`flyway_schema_history` in that environment's database.

## Security-critical areas

Change these only with a clear reason, tests, and a note in the pull request:

- Plugin order in `Application.module()`
- `setupAuthentication`, `validateUser*` (`modules/auth/AuthValidator.kt`) and `isTrustedWebClient`
  (`modules/auth/AuthClientTrust.kt`)
- `Constants.trustedWebOrigins` and CORS in `plugins/HTTP.kt`
- Token creation and lifetimes in `JwtConfig`, cookie flags in `AuthRouting.setAuthCookies`
- `MediaStorageService` and `FileValidationUtils` (file types, paths)
- `PasswordManager` and anything that reads or writes passwords

## Gotchas

- Some error objects share a code (`unknown_ids_for_create`, `unknown_ids_for_update`, and `ErrorInvalidToken`
  uses `invalid_scope`); don't rely on the code alone to tell them apart.
- `ktor-server-test-host` is pinned to 2.2.4 while Ktor is 3.2 (#64).
- The seed data function in `Databases.kt` is commented out; only the admin user is seeded.
- `../docker-compose.yaml` in the wrapper folder is old and uses outdated variable names; don't trust it for
  local setup.

## Git workflow

- **Never push to `main`.** Every change goes through a pull request.
- **One worktree per ticket.** Pick up each issue in its own git worktree on its own branch, created from an
  up-to-date `main` next to the main checkout, for example
  `git worktree add --no-track -b 'feat/#12-short-slug' '../Portfolio-Backend-#12' origin/main`. `--no-track`
  matters: without it the branch tracks `origin/main`, so a plain `git push` would target `main`. Push a new
  branch the first time with `git push -u origin '<branch>'`. Never work on a ticket in another ticket's
  worktree or on the branch checked out in the main folder. Remove the worktree (`git worktree remove`) once
  its pull request is merged.
- One issue per branch and per pull request by default. Keep pull requests small and focused.
- **Combining tickets.** Small issues, or issues that depend on each other, may share one worktree and branch.
  Name the branch after the main issue, give each issue its own commit, and list every issue in the pull
  request (`Closes #12, closes #13`). Don't combine unrelated work just because it is small.
- Branch names: `<type>/#<issue>-<short-slug>`, for example `chore/#62-update-pr-workflow`. Types: `feat`,
  `fix`, `docs`, `chore`, `test`, `refactor`. Quote branch names that contain `#` in the shell.
- Commit subjects: `<type>: [#<issue>] <imperative subject>` (max ~72 characters), for example
  `feat: [#57] Implement the CRUD flow for projects`. The type matches the branch type. Work without an issue
  uses `[#XXX]`. Add a body explaining why when it is not obvious.
- Pull request description: what changed, how it was tested, and `Closes #<issue>`
  (`.github/pull_request_template.md`).
- **AI assistants commit locally only.** Never push, open a pull request or file an issue without
  Christiano's explicit go: GitHub Actions minutes are limited.
- Do not commit build output (`build/`, `.gradle/`, `.kotlin/`), `uploads/`, `local.properties`, IDE files,
  `.mcp.json`, `.claude/settings.local.json`, `.env` files, secrets, or machine-specific settings such as an
  `org.gradle.java.home` pin.

## Privacy and spending

The backend stores user accounts (username, full name, BCrypt password hash) and the published portfolio content,
including testimonials with people's names, companies and photos. It calls no third-party services and sends
no email. Any change that touches the following needs explicit approval in an issue first:

- Collecting or storing new personal data, or exposing existing personal data in a public endpoint
- Analytics, tracking, logging of personal data, or a new third-party service or outbound network call
- Anything that spends money (paid APIs, cloud storage for media, email providers)

## Agent skills

### Issue tracker

Issues live in GitHub Issues (`C-B-Connect-I-T/CBConnectIT-Portfolio-Backend`), used through the `gh` CLI. See
`docs/agents/issue-tracker.md`.

### Triage labels

Default five-label vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`).
See `docs/agents/triage-labels.md`.

### Domain docs

Single-context repo: `CONTEXT.md` at the root and `docs/adr/` (ADR-0001 to ADR-0003). See `docs/agents/domain.md`.
