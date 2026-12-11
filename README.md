# Smart Meal Management System

A Java 17, Spring Boot and Thymeleaf web application for managing shared-mess meals, members and monthly accounts.

## Technology
- Java 17
- Spring Boot 3.3.5
- Spring MVC + Thymeleaf (HTML/CSS frontend; no JavaScript required)
- Spring Data JPA / Hibernate
- PostgreSQL for managed production hosting; MySQL profile is also available for local/self-managed deployments
- H2 in-memory database for quick development without installing MySQL
- Maven

## Run in VS Code
1. Install JDK 17 and the Java Extension Pack.
2. Open this folder in VS Code.
3. In the terminal run:

   ```bash
   mvn spring-boot:run
   ```

4. Open http://localhost:8080

The default `dev` profile uses H2, so you can run the web app before installing MySQL. Demo data is inserted automatically on the first run.

### Demo login
- Admin: `admin` / `admin123`
- Member: `rafi` / `member123`
- Manager (admin rights): `manager` / `member123`

## Run with MySQL
1. Install and start MySQL 8.
2. Create the database (or allow the JDBC URL to create it):

   ```sql
   CREATE DATABASE meal_manager CHARACTER SET utf8mb4;
   ```
3. Set credentials if needed:

   **Windows PowerShell**
   ```powershell
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   ```
4. Start the app with the MySQL profile:

   ```bash
   mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
   ```

The MySQL profile uses `ddl-auto=update`; existing tables/data are preserved where possible. Do not use the demo credentials in a real deployment.

## Main pages

The interface is server-rendered with Thymeleaf (HTML5 + CSS3, no JavaScript).
Links and pages adapt to the signed-in role.

**Shared**
- `/login` — sign in
- `/logout` — sign out (POST)
- `/reports` — monthly report (members see only their own row)

**Admin / manager**
- `/admin/dashboard` — KPI cards, member balances, today's meals, recent transactions, quick actions
- `/members` — member directory and member creation
- `/meals` — record and review breakfast, lunch and dinner
- `/deposits` — record member deposits and view deposit history
- `/expenses` — record bazar / other expenses and view history
- `/balances` — individual balance sheet for every member
- `/balance/{id}` — one member's full monthly statement
- `POST /deactivate/{id}` — deactivate an account (see **Accounts and deletion**)
- `POST /reactivate/{id}` — undo a deactivation (the row then shows a **Reactivate** button)

**Member / staff**
- `/member/dashboard` — personal meals, meal rate, deposits, cost and due
- `/my-balance` — redirects to your own statement (`/balance/{ownId}`)
- `/meals`, `/deposits`, `/expenses` — read-only, personal or mess-wide summaries

Friendly `403`, `404` and `500` pages live in `templates/error/`. The JSON error handler is scoped to the `/api` controllers, so a failed **page** request renders the HTML error page instead of a JSON body.

## Accounts and deletion
- **Deactivate** (`POST /deactivate/{id}`) is a soft delete: `active = false`, and every meal, deposit and balance stays in the reports.
- **Reactivate** (`POST /reactivate/{id}`) undoes it: the inactive row in the member directory shows a **Reactivate** button instead of **Deactivate**. Same thing through the API: `PATCH /api/members/{id}/activate`.
- A deactivated account cannot sign in ("This account is deactivated").
- If someone deactivates **their own** account, their session ends immediately and they are sent to `/login?deactivated`.
- **Hard delete** (`DELETE /api/members/{id}`) removes the account together with its meal rows and transactions, so no orphan rows can inflate the mess totals.
- Meals are one row per member per day; saving the same day again **replaces** that row, so "Recalculate Summary" never double-counts.

The JSON REST API remains available under `/api` (login, members, meals, money, reports) and is unchanged by the web layer — the Thymeleaf controllers call the same services.

## Web layer structure (OOP)
- `controller/WebController` — thin MVC controller: reads the session, checks the role, calls a service, selects a template.
- `controller/SessionUser` — tiny session helper (presentation only, no business rules).
- `templates/fragments.html` — shared layout: head, role-aware nav, alerts, month filter, footer.
- `static/css/style.css` — one hand-written responsive stylesheet (grid/flexbox, print rules, no JS).
- `WebControllerTest` — MockMvc tests that render every page and verify role isolation.

### Responsive layout (CSS only, no JavaScript)
Three breakpoints, all in `static/css/style.css`:
- **≤ 1024 px (tablet):** KPI cards and forms drop to two columns, two-panel pages stack.
- **≤ 700 px (phone):** brand and the sign-out button share one row, the navigation moves to its own row and scrolls horizontally with a fade hint, KPI cards and form fields become single column, tables scroll sideways (with a visible scrollbar on touch screens) so the Due/Status columns stay reachable.
- **print:** chrome hidden, statements and reports printed cleanly.

There is no client-side JavaScript anywhere in the app.

## Tests

```bash
mvn test
```

The suite is self-contained: it starts the app on an in-memory H2 database and re-seeds demo data, so no MySQL server is needed.

| Suite | What it proves |
| --- | --- |
| `MoneyTest`, `UserHierarchyTest`, `MealCalculatorTest`, `MessAccountTest`, `ExceptionDemoTest`, `SerializationAndConcurrencyTest` | domain model, money maths, exception hierarchy, serialization and concurrency demos |
| `WebControllerTest` (29 tests) | every page renders, model attributes are correct, role isolation, login/logout, form submissions (member, meal, deposit, expense), deactivation and reactivation, HTML error pages, REST routes available in development (disabled in production until separately secured) |
| `PasswordHasherTest` (2 tests) | BCrypt hashing and transparent legacy SHA-256 verification |
| `DeleteIntegrityTest` | deleting a meal or a member leaves no orphan rows and does not skew totals |

Baseline before production-hardening changes: 80 tests passed. This deployment update adds two password-hashing tests; run the complete suite locally or in the Vercel image build before relying on the hardened release.

## Build a runnable jar

```bash
mvn clean package          # runs the tests, then builds target/smart-meal-manager-1.0.0.jar
java -jar target/smart-meal-manager-1.0.0.jar
```

To skip the tests during packaging use `mvn clean package -DskipTests`.

## Deploy to Vercel (container deployment)

This project is a Java 17 Spring Boot + Thymeleaf server-rendered application. Production hardening includes BCrypt password hashes (legacy hashes upgrade after a successful login), per-session CSRF tokens, database-backed login throttling (5 failed attempts per username/IP per 15-minute window), shared JDBC sessions, and baseline security headers. It is **not** a static site and cannot be deployed as a Vite/React static export. Vercel's Container runtime can run an OCI container as a Function. This repository includes `Dockerfile.vercel` and a `vercel.json` Container preset.

### Required external database

Vercel container instances are stateless and may scale across instances. Use a managed PostgreSQL database (for example, a PostgreSQL provider available through the Vercel Marketplace). Do not use the H2 in-memory database in production. Database-backed Spring Session JDBC is enabled in the `prod` profile so login sessions survive instance changes.

### Vercel setup

1. Upload the contents of this project folder (the files in this ZIP are already at the project root) to a GitHub repository.
2. In Vercel, import that repository. Set the project Root Directory to `.` (the repository root), where `pom.xml`, `Dockerfile.vercel`, and `vercel.json` are located.
3. Add the environment variables below for Production and Preview only if you intend to use a separate test database there.
4. Deploy. Vercel detects `Dockerfile.vercel` and builds the container image.

Required environment variables:

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `PORT` | `8080` (must match the container listener) |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST:5432/DATABASE?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `MEAL_BOOTSTRAP_ADMIN_USERNAME` | Your first admin username |
| `MEAL_BOOTSTRAP_ADMIN_PASSWORD` | Strong password, 12 to 72 characters |
| `MEAL_BOOTSTRAP_ADMIN_FULL_NAME` | Admin display name |

The first startup creates the initial admin only when the database has no users. It does not seed demo accounts or demo financial records in production. Keep database credentials and the bootstrap password private; never commit them to Git. After the first successful admin login, remove the bootstrap username/password variables from Vercel and redeploy.

**Important:** use a managed PostgreSQL database with persistent storage. Do not use H2 or the local filesystem for production data. Vercel container instances can scale down or restart; PostgreSQL stores application data and shared login sessions.

### Local verification

```bash
java -version   # JDK 17 recommended
./mvnw clean test
./mvnw clean package
```

For Windows PowerShell, use `mvnw.cmd clean test` and `mvnw.cmd clean package` if the Maven wrapper is present.

### Vercel-specific notes

- Vercel container functions can scale to zero and restart. PostgreSQL-backed sessions and application data are therefore required; local filesystem and in-memory state are not durable.
- Container cold starts may be slower than a conventional always-on server.
- Keep the database in a region near the Vercel deployment region to reduce latency.
- Verify the deployment logs and complete a manual admin/member workflow test after deploying.
- `Dockerfile` remains for ordinary local Docker use; `Dockerfile.vercel` is the Vercel entrypoint.
