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

`/login` and `/register` also take `"rememberMe": true|false` (default `true`): when false the session ends when the browser closes.

## Contact API

`POST /api/v1/contact` with `{ "name", "phone", "email", "message" }` saves a Contact page message in the
`contact_messages` table. Phone or email (at least one) is required; the message is 10–2000 characters.
Open to everyone; when the sender is signed in the message is linked to their account. At most 5 messages
per visitor (IP) every 10 minutes.

## Solar Adviser (bill reading and advice)

The **Solar Adviser** page: upload KSEB bills → check the numbers → answer a few questions → advice
(UPS / inverter, hybrid, on-grid or off-grid solar, with sizes and reasons). Everything is free:

| Part | Tool | Notes |
|------|------|-------|
| PDF bills (from the KSEB app/website) | Apache PDFBox (library in the backend) | Reads the text exactly |
| Photos and scanned PDFs | Tesseract OCR via Tess4J (library in the backend) | Needs `backend/tessdata/eng.traineddata`, see below |
| Sunlight per district | NASA POWER API (free, no key) | Cached in memory per district |
| Sizing rules | `AdviceService.java` | All constants (panel watts, battery sizes, subsidy) are at the top |

Bills are not saved: they are read in memory and dropped after the response.

**Switching on photo reading:** download `eng.traineddata` from the official
[tesseract-ocr/tessdata](https://github.com/tesseract-ocr/tessdata) repository and put it in `backend/tessdata/`
(git-ignored), or set `TESSDATA_PATH` to its folder. Without it, PDFs still work and photos get a clear message.

**Tuning the bill reader:** the rules are in `BillParser.java`, with tests in `BillParserTest.java`. Add the text of
real KSEB bills (personal details removed) as tests and adjust the patterns until all numbers are found.

API, under `/api/v1/adviser` (open to everyone):

| Method | Path       | What it does |
|--------|------------|--------------|
| GET    | `/options` | Districts, appliance list, whether photo reading is on |
| POST   | `/bills`   | Multipart `files` (1–6 PDF/JPG/PNG, 10 MB each): the numbers found on each bill |
| POST   | `/advice`  | Confirmed bill numbers + answers → advice |

## Products catalog

The **Products** page lists home UPS / inverters, tubular and lithium batteries, solar panels, and on-grid, hybrid
and off-grid solar inverters. Product names are plain descriptions without company names.

- The starting list (31 standard sizes, no prices) comes from the `V5__products.sql` migration.
- Admins manage it on **Admin → Products**: add, edit, hide/show and delete, and set prices.
  An empty price shows "Ask for price".
- The Solar Adviser shows **matching products** under each option (`ProductMatcher.java`). It picks the smallest
  inverter that is big enough, plus panels and batteries, with lithium as an option. When every main product has a
  price, it also shows the total. Hidden products are never matched.

API: `GET /api/v1/products` (everyone, visible products only). For ADMIN accounts:
`GET / POST /api/v1/admin/products` and `PUT / DELETE /api/v1/admin/products/{id}`.

## Admin page (reading contact messages)

Admins see an **Admin** link in the navbar. It lists the Contact page messages (tabs: Open, Handled, All),
with buttons to mark a message as handled and to delete it.

To make an account an admin, put its user name in `.env` and restart the backend:

```bash
ADMIN_USERNAMES=your.user.name
```

Several names: separate them with commas. The account is made admin when the backend starts (or when it signs
up, if it does not exist yet). Sign out and in again to see the Admin link.

Admin API (ADMIN role only), under `/api/v1/admin/contact-messages`:

| Method | Path    | What it does                                               |
|--------|---------|------------------------------------------------------------|
| GET    | `/`     | Messages, newest first. `?status=open` (default), `handled` or `all` |
| PATCH  | `/{id}` | `{ "handled": true }` marks it handled, `false` opens it again |
| DELETE | `/{id}` | Deletes the message                                        |

You can also read the messages straight from the database:

```bash
docker exec solar-adviser-postgres psql -U solar_adviser -d solar_adviser -c "SELECT * FROM contact_messages ORDER BY created_at DESC;"
```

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
