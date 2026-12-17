# C.B. Connect I.T. Portfolio Backend

The REST API behind [cb-connect-it.com](https://cb-connect-it.com): it stores the portfolio content (services,
projects, tags, companies, experiences, testimonials and their images) and the admin users who manage it.
Built with [Ktor](https://ktor.io/), Exposed, Flyway and MySQL. The website is the
[Portfolio Frontend](https://github.com/C-B-Connect-I-T/CBConnectIT-Portfolio-Frontend).

Contributors and AI assistants: read [`AGENTS.md`](AGENTS.md) for the architecture, conventions and git
workflow.

## Requirements

- A JDK (Gradle uses or downloads a JDK 21 for the build itself)
- A MySQL database (any recent MySQL or MariaDB)

## Run it

Set the environment variables, then start the server:

```sh
export DATABASE_URL=jdbc:mysql://localhost:3306/portfolio
export DATABASE_USERNAME=portfolio
export DATABASE_PASSWORD=...
export JWT_SECRET=...
export ADMIN_SEED_EMAIL=admin@example.com   # used as the admin username
export ADMIN_SEED_PASSWORD=...
export CLIENT_URL=http://localhost:8081
./gradlew run
```

The API listens on [http://localhost:8080](http://localhost:8080). Flyway creates or migrates the schema on
startup and an admin user is created from `ADMIN_SEED_*` when it doesn't exist. Uploaded images go to
`uploads/` and are served at `/api/uploads/`.

## Check it

```sh
./gradlew test     # tests (SQLite, no MySQL needed)
./gradlew detekt   # lint
```

CI runs both on every pull request.

## API

- `/api/oauth/*`: login (`token`), `refresh`, `status`, `logout`
- `/api/v1/*`: users, tags, links, services, projects, job positions, companies, testimonials, experiences,
  media files

Reads are public, writes need a login. Browsers from the site's own origins use HTTP-only cookies (send
`X-Client-Type: web`); other clients use `Authorization: Bearer <token>`. A Postman collection lives in
[`docs/postman/`](docs/postman/).

## Deployment

Jenkins builds the Docker image on the server: merges to `main` deploy to develop, a `staging-vX.Y.Z` tag to
staging and a `vX.Y.Z` tag to production. See [`AGENTS.md`](AGENTS.md#deployment).
