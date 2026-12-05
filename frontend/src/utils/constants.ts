import type { CouponFrequency, DayCountConvention } from '../types/bond';

export const COUPON_FREQUENCY_LABELS: Record<CouponFrequency, string> = {
  ANNUAL: 'Annual (1x/yr)',
  SEMIANNUAL: 'Semiannual (2x/yr)',
  QUARTERLY: 'Quarterly (4x/yr)',
  MONTHLY: 'Monthly (12x/yr)',
  ZERO: 'Zero Coupon',
};

export const DAY_COUNT_LABELS: Record<DayCountConvention, string> = {
  ACT_ACT_ISDA: 'ACT/ACT ISDA',
  ACT_360: 'ACT/360',
  ACT_365_FIXED: 'ACT/365 Fixed',
  THIRTY_360_US: '30/360 US',
  THIRTY_E_360: '30E/360',
};

export interface SeededSnapshotOption {
  id: string;
  label: string;
  currency: string;
  sampleBondId: string;
}

// Mirrors Flyway V2__seed_sample_data.sql snapshot UUIDs for convenient user selection.
export const KNOWN_MARKET_SNAPSHOTS: SeededSnapshotOption[] = [
  {
    id: '22222222-2222-2222-2222-222222222201',
    label: 'USD-TREASURY-BASELINE (2025-07-15)',
    currency: 'USD',
    sampleBondId: '11111111-1111-1111-1111-111111111101',
  },
  {
    id: '22222222-2222-2222-2222-222222222202',
    label: 'INR-SOVEREIGN-BASELINE (2025-10-14)',
    currency: 'INR',
    sampleBondId: '11111111-1111-1111-1111-111111111102',
  },
];

export const CURRENCY_OPTIONS = ['USD', 'INR', 'EUR', 'GBP', 'JPY', 'SGD'] as const;
