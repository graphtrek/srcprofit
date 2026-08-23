# SrcProfit

SrcProfit is a Spring Boot application for tracking options trading positions and analyzing portfolio performance, following the TastyTrade methodology for premium selling and defined-risk strategies.

## Features

- **Options position tracking** — PUT/CALL positions with trade history
- **Multi-source market data** — Alpaca, Interactive Brokers (IBKR), and Alpha Vantage integrations
- **Financial calculations** — ROI via Black-Scholes Greeks, FIFO-based P&L analysis
- **Portfolio analytics** — Net Asset Value (NAV) tracking, open positions, cash transactions
- **IBKR Flex Query import** — scheduled import of trades, NAV, open positions, and cash transactions
- **Web UI** — server-rendered pages using JTE (Java Template Engine) with HTMX

## Tech Stack

- **Java 24**
- **Spring Boot 3.5.6** (Web MVC, Data JPA, Security, Actuator, REST Client)
- **PostgreSQL 15** with Flyway-style migrations (`src/main/resources/db/migration`)
- **JTE** for server-side templating
- **Maven** (via `./mvnw` wrapper)
- **Docker** multi-stage build / Docker Compose for local orchestration

## Project Structure

```
src/main/java/co/grtk/srcprofit/
├── config/       # Spring configuration (security, scheduling, etc.)
├── controller/   # REST and MVC endpoints
├── dto/          # Data transfer objects
├── entity/       # JPA entities
├── mapper/       # Entity <-> DTO mappers
├── repository/   # Spring Data JPA repositories
└── service/      # Business and integration logic
src/main/resources/
├── application.yaml
├── application-dev.yaml
└── db/migration/ # Database migration scripts
```

## Prerequisites

- JDK 24
- PostgreSQL 15 (or use the provided Docker Compose setup)
- Docker & Docker Compose (optional, for containerized runs)

## Configuration

The application is configured entirely through environment variables (see `env.properties` for a local template, **do not commit real credentials**). Key variables include:

| Variable | Description |
|---|---|
| `SRCPROFIT_DB_URL` / `_USER` / `_PWD` | PostgreSQL connection details |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | Admin login credentials |
| `ALPACA_DATA_URL` / `ALPACA_API_KEY` / `ALPACA_API_SECRET_KEY` | Alpaca market data API |
| `ALPHA_VINTAGE_API_KEY` | Alpha Vantage API key |
| `IBKR_DATA_URL` / `IBKR_FLEX_URL` | IBKR API endpoints |
| `IBKR_FLEX_API_TOKEN` | IBKR Flex Query token |
| `IBKR_FLEX_TRADES_ID` / `IBKR_FLEX_NET_ASSET_VALUE_ID` / `IBKR_FLEX_OPEN_POSITIONS_ID` / `IBKR_FLEX_CASH_TRX_ID` | IBKR Flex Query report IDs |
| `SERVER_PORT` | HTTP port (defaults to `8080`) |

Copy `env.properties` to a local `.env`-style file (or export the variables in your shell) with your own credentials before running.

## Running Locally

```bash
# Build
./mvnw clean install

# Run tests
./mvnw test

# Start the application
./mvnw spring-boot:run
```

The app will be available at `http://localhost:8080` (or the configured `SERVER_PORT`).

## Running with Docker Compose

```bash
docker-compose --env-file docker-compose.env up
```

This starts the application container(s) alongside a PostgreSQL database as defined in `docker-compose.yaml`.

## Documentation

Additional project documentation lives under `docs/`:

- `docs/claude-context.md` — full project context
- `docs/trading/` — TastyTrade methodology references
- `docs/architecture/` — architecture decision records
- `docs/issues/` — issue tracking

See `CLAUDE.md` for the AI agent session workflow and `HELP.md` for Spring Boot/JTE reference links.

## License

Proprietary — internal project.
