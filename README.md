# SolarAdviser

Solar Adviser website with accounts: an Angular frontend, a Spring Boot backend and a PostgreSQL database.

| Part     | Tech                               | Local address                 |
|----------|------------------------------------|-------------------------------|
| Frontend | Angular 21 (this folder)           | http://localhost:4300         |
| Backend  | Spring Boot 4, Java 21 (`backend/`)| http://localhost:8083         |
| Database | PostgreSQL 17 in Docker            | localhost:5435                |

## Run everything locally

You need Node.js, Java 21 and Docker Desktop. Run each command from this folder.

1. **One time only, create your local secrets** (writes a git-ignored `.env`):

   ```bash
   node scripts/generate-secrets.mjs --write
   ```

2. **Start the database** (Docker Desktop must be running):

   ```bash
   docker compose up -d
   ```

3. **Start the backend** (creates the tables on first start):

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

   Check it: http://localhost:8083/api/v1/health should show `"database":"UP"`.

4. **Start the frontend** in a second terminal:

   ```bash
   npx ng serve --port 4300
   ```

   Open http://localhost:4300. The dev server forwards `/api` calls to the backend (`proxy.conf.json`).

## Accounts API

All under `/api/v1/auth`:

| Method | Path        | What it does                                              |
|--------|-------------|-----------------------------------------------------------|
| POST   | `/register` | Create an account: `{ "name", "username", "password" }`   |
| POST   | `/login`    | Sign in: `{ "username", "password" }`                     |
| POST   | `/refresh`  | New access token from the httpOnly refresh cookie         |
| POST   | `/logout`   | Sign out (revokes the refresh cookie)                     |
| GET    | `/me`       | The signed-in user (needs `Authorization: Bearer <token>`) |

Passwords are stored as BCrypt hashes. User names are 3–30 characters (letters, numbers, `.`, `_`, `-`), passwords 8–72 characters.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/` (or use `--port 4300` as above). The application will automatically reload whenever you modify any of the source files.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
