"""Independent out-of-sample, mathematical reference, and adversarial invariant suite.

Executes against a running Bond Pricing Engine instance (default http://localhost:8080)
using inline bond definitions so the persisted PostgreSQL bond registry remains untouched.
"""

from __future__ import annotations

import json
import os
import random
import sys
import urllib.error
import urllib.request
from datetime import date
from decimal import Decimal, getcontext

getcontext().prec = 50

BASE_URL = os.environ.get("BOND_API_BASE_URL", "http://localhost:8080").rstrip("/")


def http_json(method: str, path: str, payload: dict | None = None) -> tuple[int, dict | list]:
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    req = urllib.request.Request(
        f"{BASE_URL}{path}",
        data=data,
        method=method,
        headers={"Content-Type": "application/json", "Accept": "application/json"},
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        return err.code, json.loads(err.read().decode("utf-8"))


def verify_day_count_conventions() -> None:
    cases = [
        ("ACT_ACT_ISDA", "2024-07-01", "2025-07-01", Decimal(184) / Decimal(366) + Decimal(181) / Decimal(365)),
        ("ACT_360", "2025-01-15", "2025-04-15", Decimal(90) / Decimal(360)),
        ("ACT_365_FIXED", "2024-01-01", "2025-01-01", Decimal(366) / Decimal(365)),
        ("THIRTY_360_US", "2025-02-28", "2025-08-31", Decimal(180) / Decimal(360)),
        ("THIRTY_E_360", "2025-02-28", "2025-08-31", Decimal(182) / Decimal(360)),
    ]
    for dcc, start, end, expected in cases:
        status, body = http_json(
            "POST",
            "/api/v1/pricing/price",
            {
                "bond": {
                    "bondCode": f"INV-DC-{dcc}",
                    "faceValue": 1000,
                    "couponRate": 0.0,
                    "couponFrequency": "ZERO",
                    "issueDate": start,
                    "settlementDate": start,
                    "maturityDate": end,
                    "currency": "USD",
                    "dayCountConvention": dcc,
                    "redemptionValue": 1000,
                },
                "yield": 0.05,
            },
        )
        assert status == 200, f"Unexpected status {status}: {body}"
        actual = Decimal(str(body["cashFlowValuations"][0]["yearFraction"]))
        diff = abs(actual - expected.quantize(Decimal("0.0000000001")))
        assert diff <= Decimal("1e-10"), f"Day-count mismatch for {dcc}: {actual} vs {expected}"


def verify_closed_form_pricing_ytm_and_risk() -> None:
    bond = {
        "bondCode": "INV-REF-5Y",
        "faceValue": 1000,
        "couponRate": 0.06,
        "couponFrequency": "SEMIANNUAL",
        "issueDate": "2025-01-15",
        "settlementDate": "2025-04-15",
        "maturityDate": "2030-01-15",
        "currency": "USD",
        "dayCountConvention": "THIRTY_360_US",
        "redemptionValue": 1000,
    }
    y = Decimal("0.0725")
    m = Decimal(2)
    b = Decimal(1) + y / m

    dirty_ref = Decimal(0)
    mac_num = Decimal(0)
    conv_num = Decimal(0)
    for k in range(1, 11):
        t = Decimal(2 * k - 1) / Decimal(4)
        cf = Decimal(1030) if k == 10 else Decimal(30)
        pv = cf * (b ** (-m * t))
        dirty_ref += pv
        mac_num += t * pv
        conv_num += pv * t * (t + Decimal(1) / m)

    accrued_ref = Decimal(15)
    clean_ref = dirty_ref - accrued_ref
    mac_ref = mac_num / dirty_ref
    mod_ref = mac_ref / b
    conv_ref = conv_num / (dirty_ref * (b ** 2))

    s_p, price_res = http_json("POST", "/api/v1/pricing/price", {"bond": bond, "yield": 0.0725})
    assert s_p == 200
    assert abs(Decimal(str(price_res["dirtyPrice"])) - dirty_ref) < Decimal("1e-5")
    assert abs(Decimal(str(price_res["accruedInterest"])) - accrued_ref) < Decimal("1e-6")
    assert abs(Decimal(str(price_res["cleanPrice"])) - clean_ref) < Decimal("1e-5")

    s_y, ytm_res = http_json(
        "POST",
        "/api/v1/pricing/yield-to-maturity",
        {"bond": bond, "targetPrice": price_res["cleanPrice"], "priceType": "CLEAN"},
    )
    assert s_y == 200 and ytm_res["converged"] is True
    assert abs(Decimal(str(ytm_res["yieldToMaturity"])) - y) < Decimal("1e-6")

    s_d, dur_res = http_json("POST", "/api/v1/analytics/duration", {"bond": bond, "yield": 0.0725})
    s_c, conv_res = http_json("POST", "/api/v1/analytics/convexity", {"bond": bond, "yield": 0.0725})
    assert s_d == 200 and s_c == 200
    assert abs(Decimal(str(dur_res["macaulayDuration"])) - mac_ref) < Decimal("1e-6")
    assert abs(Decimal(str(dur_res["modifiedDuration"])) - mod_ref) < Decimal("1e-6")
    assert abs(Decimal(str(conv_res["convexity"])) - conv_ref) < Decimal("1e-6")


def verify_out_of_sample_randomized_invariants() -> None:
    rng = random.Random(42)
    conventions = ["ACT_ACT_ISDA", "ACT_360", "ACT_365_FIXED", "THIRTY_360_US", "THIRTY_E_360"]
    frequencies = ["ANNUAL", "SEMIANNUAL", "QUARTERLY", "MONTHLY"]

    bulk_items = []
    sequential_clean = []
    for idx in range(20):
        face = rng.choice([100, 1000, 5000])
        coupon = round(rng.uniform(0.01, 0.11), 4)
        freq = frequencies[idx % len(frequencies)]
        dcc = conventions[idx % len(conventions)]
        y_low = round(rng.uniform(0.01, 0.05), 4)
        y_high = round(y_low + rng.uniform(0.01, 0.06), 4)

        bond = {
            "bondCode": f"RAND-{idx}",
            "faceValue": face,
            "couponRate": coupon,
            "couponFrequency": freq,
            "issueDate": "2025-01-15",
            "settlementDate": "2025-06-10",
            "maturityDate": f"{2027 + (idx % 6)}-01-15",
            "currency": "USD",
            "dayCountConvention": dcc,
            "redemptionValue": face,
        }

        s1, p_low = http_json("POST", "/api/v1/pricing/price", {"bond": bond, "yield": y_low})
        s2, p_high = http_json("POST", "/api/v1/pricing/price", {"bond": bond, "yield": y_high})
        assert s1 == 200 and s2 == 200

        # Invariant 1: Clean + Accrued == Dirty
        assert abs(
            Decimal(str(p_low["cleanPrice"]))
            + Decimal(str(p_low["accruedInterest"]))
            - Decimal(str(p_low["dirtyPrice"]))
        ) <= Decimal("0.000001")

        # Invariant 2: Price/yield monotonicity
        assert Decimal(str(p_low["dirtyPrice"])) > Decimal(str(p_high["dirtyPrice"]))

        # Invariant 4 & 9: No post-maturity flows, strictly ascending unique dates
        dates = [date.fromisoformat(cf["paymentDate"]) for cf in p_low["cashFlowValuations"]]
        maturity = date.fromisoformat(bond["maturityDate"])
        assert all(d <= maturity for d in dates)
        assert dates == sorted(set(dates))

        bulk_items.append({"bond": bond, "yield": y_low})
        sequential_clean.append(Decimal(str(p_low["cleanPrice"])))

    # Invariant 6: Concurrent bulk matches sequential single-bond pricing
    s_bulk, bulk_res = http_json("POST", "/api/v1/pricing/bulk", {"items": bulk_items, "persistResults": False})
    assert s_bulk == 200 and bulk_res["successCount"] == 20 and bulk_res["failureCount"] == 0
    for idx, item in enumerate(bulk_res["results"]):
        assert Decimal(str(item["pricing"]["cleanPrice"])) == sequential_clean[idx]


def verify_adversarial_rejections() -> None:
    # Yield violating compounding base (1 + y/m <= 0)
    status, err = http_json(
        "POST",
        "/api/v1/pricing/price",
        {
            "bond": {
                "bondCode": "ADV-NEG-YIELD",
                "faceValue": 1000,
                "couponRate": 0.05,
                "couponFrequency": "SEMIANNUAL",
                "issueDate": "2025-01-15",
                "settlementDate": "2025-07-15",
                "maturityDate": "2028-01-15",
                "currency": "USD",
                "dayCountConvention": "ACT_365_FIXED",
            },
            "yield": -2.5,
        },
    )
    assert status == 400 and err["errorCode"] == "INVALID_FINANCIAL_INPUT"

    # Zero-coupon with non-zero coupon rate
    status, err = http_json(
        "POST",
        "/api/v1/pricing/price",
        {
            "bond": {
                "bondCode": "ADV-BAD-ZERO",
                "faceValue": 1000,
                "couponRate": 0.05,
                "couponFrequency": "ZERO",
                "issueDate": "2025-01-15",
                "settlementDate": "2025-01-15",
                "maturityDate": "2028-01-15",
                "currency": "USD",
                "dayCountConvention": "ACT_ACT_ISDA",
            },
            "yield": 0.05,
        },
    )
    assert status == 400 and err["errorCode"] == "INVALID_FINANCIAL_INPUT"

    # Unconverged YTM under tight iteration budget returns 422, never silent 0
    status, err = http_json(
        "POST",
        "/api/v1/pricing/yield-to-maturity",
        {
            "bond": {
                "bondCode": "ADV-YTM",
                "faceValue": 1000,
                "couponRate": 0.05,
                "couponFrequency": "SEMIANNUAL",
                "issueDate": "2025-01-15",
                "settlementDate": "2025-07-15",
                "maturityDate": "2028-01-15",
                "currency": "USD",
                "dayCountConvention": "THIRTY_360_US",
            },
            "targetPrice": 999999999,
            "priceType": "CLEAN",
            "maxIterations": 5,
        },
    )
    assert status == 422 and err["errorCode"] == "PRICING_CONVERGENCE_FAILURE"


def main() -> int:
    status, health = http_json("GET", "/actuator/health")
    assert status == 200 and health["status"] == "UP", f"Backend unhealthy: {health}"

    verify_day_count_conventions()
    verify_closed_form_pricing_ytm_and_risk()
    verify_out_of_sample_randomized_invariants()
    verify_adversarial_rejections()
    print("ALL INDEPENDENT INVARIANT & ADVERSARIAL CHECKS PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
