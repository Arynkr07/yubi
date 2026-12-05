**Submission Header:** Problem 1 – High-Precision Bond Pricing Engine  
**Candidate Name:** Aryan Kumar  
**Institution & Roll Identifier:** Vellore Institute of Technology | 23BET10019  
**GitHub Repository Link:** [GitHub Repository URL]  
**Target Commit Hash:** [Exact 7-to-40 character Git SHA]

## 1. Problem Definition
Fixed-income pricing systems require exact base-10 arithmetic, deterministic day-count conventions, accurate backward coupon scheduling across leap years and month-ends, globally convergent Yield-to-Maturity (YTM) solving, analytical risk sensitivities, and bounded concurrent portfolio valuation without silent zero-fallback on errors.

## 2. Solution Approach with Use Case
1. Register instruments (`POST /api/v1/bonds`) or provide inline definitions.
2. Generate backward schedules (`GET /api/v1/bonds/{id}/cashflows`) including zero-coupon and irregular stub periods.
3. Value bonds (`POST /api/v1/pricing/price`) using flat yield, persisted PostgreSQL snapshots, or inline linear curves.
4. Solve YTM (`POST /api/v1/pricing/yield-to-maturity`) from clean or dirty prices.
5. Compute Macaulay/Modified duration, PV01, convexity, and bps shocks (`/api/v1/analytics/*`).
6. Price batches concurrently (`POST /api/v1/pricing/bulk`) with per-item `SUCCESS`/`FAILED` diagnostics.

**Trade-Off Rationale:** Chose a Spring Boot 3.5 modular monolith over microservices to avoid serialization overhead during synchronous valuation while maintaining clean package isolation (`bond`, `daycount`, `cashflow`, `marketdata`, `pricing`, `analytics`, `bulk`, `common`).

## 3. User Interface Design
Includes Swagger UI (`/swagger-ui.html`) and **BondIQ** (`frontend/`, React 19 + TypeScript + Tailwind + Recharts): a light-theme terminal with sidebar navigation across **Overview**, **Bond Registry**, **Bond Pricing**, **Risk Analytics**, and **Bulk Pricing** (with CSV export). All calculations originate strictly from backend responses.

## 4. System Architecture & Technical Approach
**Mathematical Formulation:** Each future cash flow $CF_i$ at day-count year fraction $t_i$ is discounted as $PV_i = CF_i (1 + y/m)^{-m t_i}$. Accrued interest pro-rates the enclosing coupon period by day-count ratio, with $P_{\text{clean}} = P_{\text{dirty}} - AI$. YTM solves $P_{\text{dirty}}(y) - P_{\text{target}} = 0$ via safeguarded Newton-Raphson using analytical derivatives $f'(y) = -\frac{1}{1+y/m}\sum t_i PV_i$ inside a sign-changing bracket with bisection fallback. Duration and convexity derive from the same unified loop.

**Data Structures & Primitives:**
- `BigDecimal` in `MathContext(34, HALF_EVEN)` (`DECIMAL128`); fractional powers use deterministic 42-digit guard `ln`/`exp` Taylor series (`BigDecimalMath`) avoiding IEEE-754 `double` drift.
- `TreeSet<LocalDate>` enforces strictly ascending, deduplicated coupon dates.
- Bounded `ThreadPoolExecutor` (`ArrayBlockingQueue` + `CallerRunsPolicy`) bounds concurrent bulk valuation.
- Immutable `BondSpecification` records isolate math engines from mutable JPA entities; PostgreSQL 16 + Flyway (`V1`, `V2`) enforce `CHECK` constraints and `NUMERIC(20,6)`/`NUMERIC(18,10)` precision.

## 5. Invariants, Concurrency & Edge Conditions
Guaranteed and verified across 25 JUnit/Mockito/MockMvc tests and independent Python checks:
1. $P_{\text{clean}} + AI = P_{\text{dirty}}$ within `1e-6`.
2. Strict price/yield monotonicity ($y_1 < y_2 \Rightarrow P(y_1) > P(y_2)$).
3. Zero-coupon bonds emit zero coupon payments and $D_{\text{mac}} = T$.
4. No cash flows after `maturityDate`; zero duplicate dates.
5. Deterministic `BigDecimal` parity across sequential and concurrent bulk threads.
6. Explicit HTTP 400/422 errors and structured `FAILED` bulk items—never silent `0`.

**Edge Cases Tested:** Leap-year Feb 29 EOM backward steps, `ACT/ACT ISDA` leap/non-leap year splits, `30/360 US` vs `30E/360` Feb differences, front/back stubs, mid-period accrued interest, unachievable YTM brackets, and oversized batches (`>1000`).

## 6. Empirical Benchmarks & Performance Metrics
Measured via `BondPricingBenchmark` (300 single-bond + 2 batch JIT warmups; heterogeneous 5Y–9Y portfolio across all frequencies and day-count conventions; `persistResults = false`) on Windows 11 `amd64`, 12th Gen Intel i5-12450H (8 cores/12 threads), 15.65 GB RAM, Java 24.0.2 (`-Xms256m -Xmx1024m -XX:+UseG1GC`), pool size 8:
- **Single-bond (1,000 bonds):** `448.42 ms` total, **2,230.0 bonds/sec** (`p50=0.306 ms`, `p95=1.428 ms`, `p99=2.082 ms`).
- **Sequential bulk (500 bonds × 10 runs):** `p50=220.35 ms`, `p95=338.15 ms`, `p99=338.15 ms` (**2,269.1 bonds/sec**).
- **Concurrent bulk (500 bonds × 10 runs, 8 threads):** `p50=52.09 ms`, `p95=59.15 ms`, `p99=59.15 ms` (**9,598.7 bonds/sec**, **4.23x speedup**).

## 7. Trade-Off Analysis & Scalability Limits
- **Precision vs Speed:** 34-digit `BigDecimalMath` is ~15–20× slower than `double`, deliberately trading raw CPU speed for exact decimal reproducibility.
- **10× Scale Bottlenecks & Remediation:** At 10× load (10,000+ bonds/batch), per-item DB lookups for persisted `bondId`/`snapshotId` and synchronous HTTP timeouts become bottlenecks. Remediation: batch pre-fetch `bonds`/`snapshots` via `findAllById`, switch bulk submission to async job IDs with paginated/streamed results, batch JDBC audit writes, and enable horizontal stateless worker replicas behind a load balancer.

## 8. AI Assistance Audit Log
Used Antigravity (Gemini) and IDE tooling to scaffold Spring Boot boilerplate, DTOs, React UI components, Flyway SQL, and test cases.
- **Diagnosed AI Bug #1:** Initial `BigDecimalMath` static field ordering initialized `LN2 = computeLnViaHalley(TWO)` before `EPSILON = new BigDecimal("1e-40")`, causing `ExceptionInInitializerError` (`NullPointerException`) across 13 tests. Fixed field initialization order, deduplicated `computeLnViaHalley`, and verified 25/25 passing tests.
- **Diagnosed AI Bug #2:** Initial analytical test assertion rounded two sub-terms prematurely (`972.914042`), failing against the engine's exact unrounded `972.914043`; verified independently with 50-digit Python `Decimal`.
