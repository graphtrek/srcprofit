# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

SrcProfit is a Spring Boot 3.5 / Java 24 app for tracking options positions (TastyTrade-style premium selling), with PostgreSQL, JTE + HTMX server-rendered UI, and market/portfolio data from Alpaca, IBKR (REST + Flex Query), and Alpha Vantage.

## Commands

```bash
./mvnw clean install                 # build (also runs JTE template generation + tests; this is what CI runs)
./mvnw test                          # all tests
./mvnw test -Dtest=OptionServiceTest                    # one test class
./mvnw test -Dtest=OptionServiceTest#methodName         # one test method
./mvnw spring-boot:run               # run (needs env vars, see below)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # dev profile: JTE hot reload, non-secure session cookie
docker-compose --env-file docker-compose.env up         # app + Postgres
```

There is no lint/format plugin configured. CI (`.github/workflows/ci.yml`) runs `./mvnw clean install` and then builds/pushes a Docker image on master/develop.

### Configuration
`application.yaml` reads everything from env vars (`SRCPROFIT_DB_URL/_USER/_PWD`, `ADMIN_USERNAME/_PASSWORD`, `ALPACA_*`, `ALPHA_VINTAGE_API_KEY`, `IBKR_DATA_URL`, `IBKR_FLEX_*`); `env.properties` is the template. Admin credentials are no longer hardcoded — they must be supplied.

Tests that hit external APIs use `condition/ApiAvailabilityCondition` and are skipped unless `ALPACA_API_KEY` and `ALPHA_VINTAGE_API_KEY` are set.

## Architecture

Layering under `src/main/java/co/grtk/srcprofit/`: `controller` → `service` → `repository` (Spring Data JPA), with `dto` and `mapper` between entities and views. Beyond the obvious, these cross-file facts matter:

- **Templates are JTE, precompiled.** Templates live in `src/main/jte/*_jte.jte` (not `resources/`). The `jte-maven-plugin` generates classes at `generate-sources`; in production `usePrecompiledTemplates: true`, so a template change requires a rebuild unless the `dev` profile is active. Controllers return the template name and HTMX handles partial updates.
- **Data ingestion is scheduled, not request-driven.** `ScheduledJobsService` is the single place for all `@Scheduled` jobs (Flex trades / NAV / open positions / cash transactions imports, Alpaca and IBKR market-data refresh, option snapshots). It only wraps and logs; the work is in `FlexReportsService` (IBKR Flex Query: request report → poll → parse CSV/XML, with retry on "waiting for report") and `MarketDataService` (orchestrates `AlpacaService`, `IbkrService`, `OptionService`, `InstrumentService`). Javadoc on the jobs mentions 6-hour schedules but the actual `fixedDelay` values are in the annotations (120 min for four jobs, plus 5, 15, 360 (two jobs) and 1440 min ones) — trust the annotations. Import runs are recorded via `FlexStatementResponseEntity` (surfaced by `FlexImportHistoryController`).
- **Position math lives in `mapper/`.** `PositionMapper`, `PositionCalculationHelper`, and `PositionCalculationConstants` compute ROI/annualised return, days-to-expiry, time-weighted values, etc. `VirtualPositionService` and `OptionService` build on them; `OptionSnapshotService` stores calculated fields per option snapshot. Any change to formulas should be covered by the calculation tests (`PositionCalculationHelperTest`, `TimeWeightedCalculationTest`, `ManualCalculationTest`, `OptionServiceNanFixTest`).
- **Monetary values use `BigDecimal`, never `double`** (project rule).
- **Schema management is manual.** There is no Flyway/Liquibase dependency; `db/migration/V00N__*.sql` files are applied by hand, and Hibernate config in `application.yaml` is under `spring.jpa.properties.hibernate`. Add a new numbered SQL file when changing entity columns, and don't assume migrations run automatically.
- **Security:** `SecurityConfig` provides a single admin login (form login, `LoginController`). Session cookie is `secure` in prod, relaxed in `dev`. Virtual threads are enabled.
- **External HTTP** goes through Spring `RestClient` configured in `RestClientConfig`; Jackson in `ObjectMapperConfig`.

## Project workflow conventions

- Branches: develop on `claude`; `master` is production — never commit directly to master.
- Custom slash commands in `.claude/commands/`: `/start-session`, `/end-session`, `/full-context`, `/commit-wip`, `/commit`, `/commit-review`, `/ship` (tiers: WIP → tests only → format+tests+coverage → full CI + PR + merge). Specialist subagents are in `.claude/agents/`.
- Context docs: `docs/claude-active-context.md` (daily), `docs/claude-context.md` (full), `docs/sessions/`. Before any session handoff read `docs/workflow/session-state-transfer-protocol.md` and `docs/planning/definition-of-done.md`.
- Issues: copy `docs/issues/TEMPLATE.md` to `docs/issues/ISSUE-XXX-description.md`, then run `python3 scripts/update_issue_index.py`. `docs/issues/README.md` is auto-generated — never edit it by hand.
- Don't claim "done" with failing tests; validate financial calculations against broker (IBKR/Alpaca) data; read API docs rather than guessing behavior.
