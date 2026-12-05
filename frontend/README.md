# BondIQ — Fixed Income Analytics Frontend

Institutional React 19 + TypeScript + Vite web interface for the **High-Precision Bond Pricing Engine** (`com.yubi:bond-pricing-engine:1.0.0`).

---

## Technology Stack

- **React 19** & **TypeScript**
- **Vite 7** & **Tailwind CSS v4**
- **React Router v7**
- **Axios** (centralized client, timeouts, normalized backend `ApiErrorResponse` handling)
- **Recharts** (yield curve, maturity distribution, sensitivity shock visualization)
- **React Hook Form** + **Zod** (bond registration & input validation)
- **Lucide React** (clean financial UI iconography)

---

## Quick Start

### 1. Ensure Backend Is Running
The Spring Boot backend must be running on port `8080`:

```powershell
# From C:\Users\ak061\Documents\yubi
$env:POSTGRES_PORT="5433"; docker compose up
```

### 2. Install & Run Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

### 3. Production Build & Type Check

```bash
npm run build
```

---

## Environment & CORS Configuration

Copy `.env.example` to `.env` if you want to customize runtime variables:

```ini
VITE_API_BASE_URL=http://localhost:8080
VITE_BULK_MAX_BATCH_SIZE=1000
```

### Proxy Mode vs. Direct Cross-Origin Mode
- **Default Vite Dev Mode (no `.env` file)**: `API_BASE_URL` defaults to `""`, so Axios requests (`/api/v1/**`, `/actuator/health`) flow through the Vite dev proxy configured in `vite.config.ts` (`http://localhost:8080`). This works with zero modifications to the backend.
- **Direct Cross-Origin Mode (`VITE_API_BASE_URL=http://localhost:8080` in `.env` or production SPA hosting)**: Because the existing Spring Boot backend does not emit CORS headers by default, add a `WebMvcConfigurer` bean in the backend if you call `http://localhost:8080` directly from `http://localhost:5173`:

```java
package com.yubi.bond.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:5173")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
        registry.addMapping("/actuator/health")
                .allowedOrigins("http://localhost:5173")
                .allowedMethods("GET");
    }
}
```

---

## Implemented Pages & Backend API Mapping

| Page | Route | Backend Endpoints |
| :--- | :--- | :--- |
| Overview (Dashboard) | `/` | `GET /actuator/health`, `GET /api/v1/bonds`, `POST /api/v1/pricing/price` (seeded snapshot curve check) |
| Bond Registry | `/bonds` | `GET /api/v1/bonds`, `POST /api/v1/bonds`, `GET /api/v1/bonds/{id}`, `GET /api/v1/bonds/{id}/cashflows` |
| Bond Pricing Workspace | `/pricing` | `POST /api/v1/pricing/price`, `POST /api/v1/pricing/yield-to-maturity` |
| Risk Analytics | `/analytics` | `POST /api/v1/analytics/duration`, `POST /api/v1/analytics/convexity`, `POST /api/v1/analytics/sensitivity` |
| Bulk Pricing | `/bulk-pricing` | `POST /api/v1/pricing/bulk` |

All financial computations (prices, accrued interest, discount factors, YTM, duration, convexity, and yield shocks) are executed strictly by the backend Java `BigDecimal` engine—never approximated in the browser.
