# High-Precision Bond Pricing Engine

A deterministic fixed-income bond pricing, yield-to-maturity (YTM), risk analytics, and concurrent bulk valuation service built in Java 21 and Spring Boot 3.5.

---

## 1. Problem Description

Fixed-income valuation requires exact base-10 arithmetic, strict day-count conventions, accurate coupon scheduling across leap years and month-end dates, safeguarded numerical root finding for YTM, and high-throughput concurrent portfolio pricing without silent error suppression. This system implements a clean modular monolith using `BigDecimal` (`DECIMAL128`, `HALF_EVEN`) for all financial math, backed by PostgreSQL and Flyway migrations.

---

## 2. Architecture

```mermaid
flowchart TB
    Client["REST Client / Swagger UI"] --> Controllers["REST Controllers<br/>(BondController, PricingController, AnalyticsController)"]
    Controllers --> Bulk["bulk<br/>Bounded ThreadPoolExecutor"]
    Controllers --> Bond["bond<br/>Validation & Master CRUD"]
    Controllers --> Pricing["pricing<br/>PricingService, YtmService, BondMathKernel"]
    Controllers --> Analytics["analytics<br/>Duration, Convexity, Sensitivity"]
    Bulk --> Pricing
    Pricing --> CashFlow["cashflow<br/>Schedule Generator (EOM & Stubs)"]
    Pricing --> DayCount["daycount<br/>ACT/ACT ISDA, ACT/360, ACT/365, 30/360 US, 30E/360"]
    Pricing --> MarketData["marketdata<br/>Linear-Interpolated Yield Curve"]
    Analytics --> CashFlow
    Analytics --> Pricing
    Bond --> DB[("PostgreSQL 16 + Flyway")]
    MarketData --> DB
    Pricing --> DB
```

### Package Layout (`com.yubi.bond`)
- `bond` – Instrument master entity, immutable `BondSpecification`, `BondValidator`, `BondMapper`, CRUD service & controller.
- `cashflow` – Regular (`ANNUAL`, `SEMIANNUAL`, `QUARTERLY`, `MONTHLY`), `ZERO`-coupon, EOM/leap-year backward schedules, and irregular front/back stub generation.
- `daycount` – Isolated strategy implementations for `ACT/ACT ISDA`, `ACT/360`, `ACT/365 Fixed`, `30/360 US`, and `30E/360`.
- `pricing` – Pure `BondMathKernel`, deterministic `BigDecimalMath` (`ln`, `exp`, `pow`), clean/dirty/accrued valuation, safeguarded Newton-Raphson YTM solver, and `REQUIRES_NEW` audit logging.
- `analytics` – Macaulay duration, Modified duration, PV01, analytical convexity, and full-revaluation basis-point shock sensitivity.
- `marketdata` – Persisted yield-curve snapshots and deterministic piecewise-linear interpolation (`YieldCurveModel`).
- `bulk` – Bounded `ThreadPoolExecutor` + `ArrayBlockingQueue` with `CallerRunsPolicy`, per-item validation, and structured success/failure responses.
- `common` – Precision constants, `BigDecimalMath`, domain exceptions, OpenAPI config, and `@RestControllerAdvice`.

---

## 3. Technology Stack

| Component | Version |
| :--- | :--- |
| Java | 21 (`maven.compiler.release=21`) |
| Spring Boot | 3.5.16 |
| Spring Data JPA / Hibernate | 6.6.53.Final |
| PostgreSQL / Driver | PostgreSQL 16.8 (`42.7.11`) |
| Flyway | 11.7.2 |
| Springdoc OpenAPI (Swagger) | 2.8.17 |
| JUnit 5 / Mockito | Spring Boot 3.5.16 managed (`Mockito 5.17.0`) |
| H2 (test profile) | 2.3.232 |
| Docker / Compose | Multi-stage `eclipse-temurin:21-jre-jammy` |

---

## 4. Setup & Run Instructions

### Option A: One-Command Docker Compose (Recommended)
```bash
docker compose up --build
```
*(If host port `5432` is already occupied locally, run `POSTGRES_PORT=5433 docker compose up --build` or `$env:POSTGRES_PORT="5433"; docker compose up --build` in PowerShell.)*
Services started:
- **PostgreSQL 16.8** on `localhost:5432` (`bond_pricing`, user `yubi`, password `yubi_secret`)
- **Bond Pricing Engine** on `http://localhost:8080`
- **Flyway** automatically creates the schema (`V1__init_schema.sql`) and seeds sample bonds and USD/INR yield curves (`V2__seed_sample_data.sql`).

Health check & Swagger UI:
- Health: `http://localhost:8080/actuator/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

### Option B: Local PostgreSQL Setup & Run with Maven Wrapper
1. **Start a PostgreSQL 16+ instance** and create the database and role (or supply your own via environment variables):
   ```sql
   CREATE USER yubi WITH PASSWORD '<your-local-password>';
   CREATE DATABASE bond_pricing OWNER yubi;
   ```
2. **Configure datasource environment variables** (overriding `src/main/resources/application.yml` defaults):
   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/bond_pricing
   export SPRING_DATASOURCE_USERNAME=yubi
   export SPRING_DATASOURCE_PASSWORD=<your-local-password>
   ```
   On Windows PowerShell:
   ```powershell
   $env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/bond_pricing"
   $env:SPRING_DATASOURCE_USERNAME="yubi"
   $env:SPRING_DATASOURCE_PASSWORD="<your-local-password>"
   ```
3. **Run the application** (Flyway automatically applies `V1__init_schema.sql` and `V2__seed_sample_data.sql` on boot, and Hibernate validates the schema via `ddl-auto: validate`):
   ```bash
   ./mvnw spring-boot:run
   ```

---

## 5. API Documentation

| Method | Path | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/bonds` | Create a new bond instrument |
| `GET` | `/api/v1/bonds` | List all registered bonds |
| `GET` | `/api/v1/bonds/{id}` | Retrieve bond details by UUID |
| `GET` | `/api/v1/bonds/{id}/cashflows` | Generate full coupon & principal schedule |
| `POST` | `/api/v1/pricing/price` | Price a bond (manual yield, snapshotId, or inline yieldCurve) |
| `POST` | `/api/v1/pricing/yield-to-maturity` | Solve YTM from target `CLEAN` or `DIRTY` price |
| `POST` | `/api/v1/pricing/bulk` | Concurrent bulk valuation with per-item status |
| `POST` | `/api/v1/analytics/duration` | Macaulay duration, Modified duration, and PV01 |
| `POST` | `/api/v1/analytics/convexity` | Analytical bond convexity |
| `POST` | `/api/v1/analytics/sensitivity` | Revaluation across configurable bps yield shocks |
| `GET` | `/actuator/health` | Application & DB health status |

---

## 6. Sample Evaluation Workflow (`curl`)

Seeded sample IDs from Flyway `V2__seed_sample_data.sql`:
- `UST-5Y-2030`: `11111111-1111-1111-1111-111111111101`
- `INR-GSEC-2033`: `11111111-1111-1111-1111-111111111102`
- `USD-TREASURY-BASELINE` snapshot: `22222222-2222-2222-2222-222222222201`

```bash
# 1. Check health & list seeded bonds
curl -s http://localhost:8080/actuator/health
curl -s http://localhost:8080/api/v1/bonds

# 2. Create a new bond
curl -s -X POST http://localhost:8080/api/v1/bonds \
  -H "Content-Type: application/json" \
  -d '{
    "bondCode": "YUBI-CORP-2030",
    "faceValue": 1000.00,
    "couponRate": 0.06,
    "couponFrequency": "SEMIANNUAL",
    "issueDate": "2025-01-15",
    "maturityDate": "2030-01-15",
    "settlementDate": "2025-04-15",
    "currency": "USD",
    "dayCountConvention": "THIRTY_360_US",
    "redemptionValue": 1000.00
  }'

# 3. Inspect cash-flow schedule for seeded UST-5Y-2030
curl -s http://localhost:8080/api/v1/bonds/11111111-1111-1111-1111-111111111101/cashflows

# 4. Price seeded bond with manual yield (5.25%)
curl -s -X POST http://localhost:8080/api/v1/pricing/price \
  -H "Content-Type: application/json" \
  -d '{"bondId":"11111111-1111-1111-1111-111111111101","yield":0.0525}'

# 5. Price seeded bond using persisted USD yield-curve snapshot
curl -s -X POST http://localhost:8080/api/v1/pricing/price \
  -H "Content-Type: application/json" \
  -d '{"bondId":"11111111-1111-1111-1111-111111111101","snapshotId":"22222222-2222-2222-2222-222222222201"}'

# 6. Solve YTM from target clean price
curl -s -X POST http://localhost:8080/api/v1/pricing/yield-to-maturity \
  -H "Content-Type: application/json" \
  -d '{"bondId":"11111111-1111-1111-1111-111111111101","targetPrice":970.50,"priceType":"CLEAN"}'

# 7. Risk analytics (duration, convexity, sensitivity)
curl -s -X POST http://localhost:8080/api/v1/analytics/duration \
  -H "Content-Type: application/json" \
  -d '{"bondId":"11111111-1111-1111-1111-111111111101","yield":0.0525}'

curl -s -X POST http://localhost:8080/api/v1/analytics/sensitivity \
  -H "Content-Type: application/json" \
  -d '{"bondId":"11111111-1111-1111-1111-111111111101","yield":0.0525,"shockBpsList":[-100,-50,0,50,100]}'

# 8. Concurrent bulk pricing (1 valid + 1 invalid to show structured failure)
curl -s -X POST http://localhost:8080/api/v1/pricing/bulk \
  -H "Content-Type: application/json" \
  -d '{
    "items": [
      {"bondId":"11111111-1111-1111-1111-111111111101","yield":0.0525},
      {"bondId":"99999999-9999-9999-9999-999999999999","yield":0.0525}
    ]
  }'
```

---

## 7. Testing Instructions

Run the complete unit and Spring Boot integration test suite (25 tests across 6 test classes):
```bash
./mvnw test
```
On Windows PowerShell:
```powershell
.\mvnw.cmd test
```

Run the independent out-of-sample & adversarial invariant verification script against a running backend (`http://localhost:8080`):
```bash
python tests/verify_invariants.py
```

---

## 8. Benchmark Instructions & Measured Results

Run the reproducible in-process benchmark (`BondPricingBenchmark`):
- Linux/macOS: `./scripts/run-benchmark.sh`
- Windows PowerShell: `.\scripts\run-benchmark.ps1`

### Benchmark Methodology
- **Workload Mix**: Synthetic heterogeneous portfolio cycling across `ANNUAL`, `SEMIANNUAL`, `QUARTERLY`, and `MONTHLY` frequencies, maturities from 5 to 9 years, and all five day-count conventions (`ACT/ACT ISDA`, `ACT/360`, `ACT/365 Fixed`, `30/360 US`, `30E/360`).
- **JIT Warmup**: 300 single-bond pricing calls plus 2 full 500-bond concurrent bulk batches prior to measurement.
- **Measurement Protocol**:
  - *Single-bond*: 1,000 sequential calls with per-call nanosecond timing (`System.nanoTime()`) sorted for nearest-rank `p50`, `p95`, and `p99`.
  - *Sequential bulk*: 10 independent runs of 500 bonds each.
  - *Concurrent bulk*: 10 independent runs of 500 bonds each dispatched to the bounded 8-thread `ThreadPoolExecutor`.
- **Scope**: Measures pure in-process validation, schedule generation, and `BigDecimal` valuation (`persistResults = false`) without HTTP serialization or database write overhead.

### Measured Environment & Results
- **CPU**: 12th Gen Intel(R) Core(TM) i5-12450H (8 cores, 12 logical processors)
- **RAM**: 15.65 GB
- **OS**: Windows 11 (`amd64`)
- **JVM**: Java 24.0.2 (`Java HotSpot(TM) 64-Bit Server VM`), `-Xms256m -Xmx1024m -XX:+UseG1GC`
- **Bulk Thread Pool**: `concurrency = 8`

| Benchmark Workload | Volume | Total / Median Latency | p50 | p95 | p99 | Throughput |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Single-Bond Pricing | 1,000 bonds | 448.42 ms total | 0.306 ms | 1.428 ms | 2.082 ms | 2,230.0 bonds/sec |
| Sequential Bulk Pricing | 500 bonds x 10 runs | 220.35 ms median | 220.35 ms | 338.15 ms | 338.15 ms | 2,269.1 bonds/sec |
| Concurrent Bulk Pricing (8 threads) | 500 bonds x 10 runs | 52.09 ms median | 52.09 ms | 59.15 ms | 59.15 ms | 9,598.7 bonds/sec (**4.23x speedup**) |

---

## 9. Known Limitations

1. **No Holiday / Business-Day Calendars**: Cash-flow dates use calendar schedules with EOM preservation without market-specific holiday roll conventions (e.g., Modified Following).
2. **Bullet Fixed-Rate & Zero-Coupon Only**: Callable, puttable, sinking-fund, inflation-linked, and floating-rate bonds are outside scope.
3. **Yield Curve Model**: Uses piecewise-linear zero-rate interpolation with flat extrapolation rather than cubic splines or Nelson-Siegel-Svensson parameterization.
4. **Synchronous Bulk HTTP**: `/api/v1/pricing/bulk` executes synchronously within a bounded batch limit (`maxBatchSize = 1000`); larger institutional portfolios would require async job polling or batch pre-fetching.
