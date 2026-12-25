# EcoTrace – Campus Plant Survey

A Spring Boot and PostgreSQL web application for surveying, mapping, and managing campus flora, with JWT authentication, Excel import/export, offline-friendly sync support, and Flyway database migrations.

## Tech Stack
- **Backend:** Java, Spring Boot (`3.5.5`), Maven
- **Database:** PostgreSQL with Flyway migrations (`V1__init_schema.sql`, `V2__drop_mongo_id.sql`)
- **Security:** Spring Security with JWT authentication
- **Frontend:** Static single-page web UI (`src/main/resources/static/index.html`)
- **Containerization:** Docker & Docker Compose (`Dockerfile`, `docker-compose.yml`)
- **Migration Utility:** `tools/mongo-migrator` (`MongoToPostgresMigrator`)

## Project Structure
```text
EcoTrace-main/
├── src/main/java/com/gss/plantmap/
│   ├── CampusPlantSurveyApplication.java
│   ├── config/          # SecurityConfig, ApiExceptionHandler
│   ├── controller/      # ApiController, AuthController, ExcelController, UploadResourceController
│   ├── model/           # Area, AuditLog, Campus, Observation, PlantMaster, Tombstone, User
│   ├── repository/      # Spring Data JPA repositories
│   ├── security/        # JwtFilter, JwtService, SecurityUtils, UserPrincipal
│   └── service/         # DocumentStoreService, EntityMapCodec, SyncService
├── src/main/resources/
│   ├── application.yml
│   ├── db/migration/    # Flyway SQL migrations (V1, V2)
│   └── static/          # index.html
├── src/test/java/com/gss/plantmap/
│   ├── controller/      # AuthControllerTest, SecurityProtectionTest
│   ├── integration/     # StudentWorkflowIntegrationTest
│   ├── security/        # JwtServiceTest
│   └── service/         # DocumentStorePreservationTest, EntityMapCodecTest, SyncServiceTest, UserIsolationTest
├── scripts/
│   ├── setup_db_roles.sql
│   └── verify_migration.sql
├── tools/mongo-migrator/ # Standalone Maven tool for migrating MongoDB data to PostgreSQL
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── run-backend.bat
├── .env.example
├── MIGRATION_GUIDE.md
└── SETUP-GOOGLE-MAPS.md
```

## Prerequisites
- **Java** (JDK 25 verified locally)
- **Apache Maven** (`mvn` installed on system PATH; no `mvnw` wrapper included)
- **PostgreSQL** running locally on `localhost:5432` (or via `docker-compose.yml`)

## Configuration
Copy `.env.example` or configure the following environment variables. Defaults are read from `src/main/resources/application.yml` and `run-backend.bat`:

| Variable | Default | Description |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/campus_ecomap` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `postgres` | PostgreSQL username |
| `DB_PASSWORD` | *(empty — required)* | PostgreSQL password (required for SCRAM auth) |
| `APP_USERNAME` | `admin` | Default app login username (set in `run-backend.bat`) |
| `APP_PASSWORD` | `admin123` | Default app login password (set in `run-backend.bat`) |
| `JWT_SECRET` | *(32+ char secret)* | Signing secret for JWT tokens (set in `run-backend.bat`) |

## Running Locally (Windows PowerShell)
```powershell
cd "<path-to>\EcoTrace-main"
$env:DB_PASSWORD="your-postgres-password"
.\run-backend.bat
```
Once started, Flyway will automatically apply pending migrations and the app will be available at `http://localhost:8080` (or the port shown in Tomcat startup logs).

Alternatively, run directly with Maven after setting the required environment variables:
```powershell
mvn spring-boot:run
```

## Running Tests
```powershell
mvn test
```


## Troubleshooting
- **SCRAM authentication error (`no password was provided`):** Set `$env:DB_PASSWORD="your-postgres-password"` in the same PowerShell session before running `.\run-backend.bat`.
- **`mvnw.cmd` not recognized:** This project uses system Maven (`mvn`), not the Maven wrapper.
- **Folder locked / "Access is denied" when renaming:** Stop the Java Language Server process (`Get-Process java`), then rename using `cmd /c ren "<old>" "<new>"` from an Administrator PowerShell.
````[cite: 1]
