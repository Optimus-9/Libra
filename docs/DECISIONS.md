# Libra — Architectural & Technical Decisions

This log records every environment adaptation, dependency pin, and clarification made during development.

---

## D-001: Installed JDK 26.0.2 Runtime with Java 21 Compilation Target

- **Context**: specifies Java 21 LTS, and the project requirement mandates Java 21 as the compilation target. Inspection of the local machine found Oracle JDK `26.0.2` installed at `C:\Program Files\Java\jdk-26.0.2`, no JDK 21 installation present, `JAVA_HOME` unset, and `PATH` pointing to `C:\Program Files\Common Files\Oracle\Java\javapath\java.exe` (which hangs inside the sandboxed terminal).
- **Decision**: Pin `<java.version>21</java.version>` and `<maven.compiler.release>21</maven.compiler.release>` in `backend/pom.xml` so compiled bytecode strictly targets Java 21, while executing Maven Wrapper (`.\mvnw.cmd`) and the local JVM with `JAVA_HOME=C:\Program Files\Java\jdk-26.0.2`.
- **Rationale**: Preserves strict Java 21 language/bytecode compliance for academic grading and deployment containers without requiring manual JDK downgrade on the developer workstation.

## D-002: Spring Boot 4.1.3 Modular Starters & MongoDB Property Prefix

- **Context**: Spring Boot `4.1.3` is specified in `the project specification`. `start.spring.io`'s metadata API uses ID `4.1.3.RELEASE`, whereas Maven Central publishes the parent POM under `<version>4.1.3</version>`. Spring Boot 4 also modularized web/test starters (`spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test`), upgraded JSON processing to Jackson 3 (`tools.jackson.*`), moved `@WebMvcTest` to `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, and changed the MongoDB URI property to `spring.mongodb.uri`.
- **Decision**: Pin `spring-boot-starter-parent` to `<version>4.1.3</version>` with Spring Boot 4 modular starter coordinates, Jackson 3 `JsonMapper`, and `spring.mongodb.uri`.

## D-003: Separation of Application Liveness (`/api/health`) and Database Connectivity (`/api/health/db`)

- **Context**: specifies `GET /api/health` performing a safe database ping (`503` if unavailable), whereas the the system deliverable explicitly calls for a minimal public health-check API plus a separate database connectivity check that does not expose credentials or sensitive configuration. Also, `MONGODB_URI` is not yet configured locally.
- **Decision**: Provide both endpoints:
  - `GET /api/health`: Public application liveness check returning `200 OK` `{ "status": "UP", "service": "libra-backend" }`.
  - `GET /api/health/db`: Public, credential-safe database readiness check that verifies `MONGODB_URI` is configured and runs a MongoDB `{ ping: 1 }` command, returning `200 OK` `{ "status": "UP", "database": "reachable" }` or `503 Service Unavailable` `{ "status": "DOWN", "database": "unreachable", "code": "DATABASE_UNAVAILABLE", "message": "..." }` without leaking URIs, cluster names, credentials, or stack traces.
- **Startup Safety**: Configure `spring.mongodb.uri=${MONGODB_URI:mongodb://localhost:27017/libra_db}` ONLY as a syntax-valid fallback when `MONGODB_URI` is absent, while `DatabaseHealthService` checks whether `MONGODB_URI` is explicitly non-blank before pinging so an unconfigured environment reports `503` immediately instead of silently querying an unintended local MongoDB instance or failing Spring context startup before `/api/health` can respond. (In the system+, `DemoDataInitializer` and repositories will likewise require `MONGODB_URI` to be explicitly configured in non-test profiles.)

## D-004: Atlas Database Naming (`libra_db`)

- **Context**: uses `libra_dev` / `libra_demo` in sample URIs, while the provisioned Atlas cluster `LibraCluster` uses database `libra_db`.
- **Decision**: Standardize `.env.example` and documentation on `libra_db` on `LibraCluster`.

## D-005: Design Palette, Fonts & shadcn/ui JS Alignment

- **Context**: lists suggested tokens (`#F7F6F1`, `#245B47`) and marks `shadcn/ui` optional. The project design brief explicitly mandates `#F7F6F2` warm off-white background, `#263F35` deep forest green primary, `#B68D57` muted ochre accent, `#202622` ink typography, `Inter` + `Lora` fonts, and `shadcn/ui` components compatible with React + JavaScript.
- **Decision**: Standardize `DESIGN.md` and `frontend/src/index.css` on the `#F7F6F2` / `#263F35` / `#B68D57` / `#202622` editorial palette, bundle `@fontsource/inter` and `@fontsource/lora` locally (avoiding external CDN flakiness), and structure `frontend/src/components/ui/` using `shadcn/ui` JS conventions (`components.json` with `tsx: false`, `jsconfig.json`, `tailwindcss` v4 + `@tailwindcss/vite`, `clsx`, `tailwind-merge`, `class-variance-authority`).

## D-006: Windows PowerShell `npm.cmd` Invocation

- **Context**: Local Windows PowerShell execution policy blocks `npm.ps1` (`UnauthorizedAccess`).
- **Decision**: Document and execute `npm.cmd` / `npx.cmd` when running npm commands from PowerShell.

## D-007: Mockito JVM Agent Configuration in `maven-surefire-plugin`

- **Context**: Running JUnit/Mockito tests on JDK 26 triggers Mockito's dynamic self-attach deprecation warning (`self-attaching to enable the inline-mock-maker`), which can also stall inside restricted environments.
- **Decision**: Configure `maven-surefire-plugin` in `backend/pom.xml` with `-javaagent:${settings.localRepository}/org/mockito/mockito-core/${mockito.version}/mockito-core-${mockito.version}.jar` (using the Spring Boot BOM-managed `${mockito.version}`).
- **Rationale**: Eliminates self-attach warnings, ensures clean execution on JDK 21–26+, and keeps Maven offline/sandbox test runs fast and deterministic.
