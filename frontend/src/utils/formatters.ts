import type { CouponFrequency, DayCountConvention } from '../types/bond';
import { COUPON_FREQUENCY_LABELS, DAY_COUNT_LABELS } from './constants';

export function formatCurrency(
  value: number | null | undefined,
  currency = 'USD',
  decimals = 2,
): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return '—';
  }
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency,
      minimumFractionDigits: decimals,
      maximumFractionDigits: decimals,
    }).format(value);
  } catch {
    return `${currency} ${formatNumber(value, decimals)}`;
  }
}

export function formatNumber(
  value: number | null | undefined,
  decimals = 4,
): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return '—';
  }
  return new Intl.NumberFormat('en-US', {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  }).format(value);
}

export function formatPercentFromDecimal(
  decimalRate: number | null | undefined,
  decimals = 4,
): string {
  if (decimalRate === null || decimalRate === undefined || Number.isNaN(decimalRate)) {
    return '—';
  }
  return `${formatNumber(decimalRate * 100, decimals)}%`;
}

export function formatBps(bps: number | null | undefined): string {
  if (bps === null || bps === undefined || Number.isNaN(bps)) {
    return '—';
  }
  const sign = bps > 0 ? '+' : '';
  return `${sign}${bps} bps`;
}

export function formatDate(isoDate: string | null | undefined): string {
  if (!isoDate) {
    return '—';
  }
  return isoDate.slice(0, 10);
}

export function formatDateTime(isoDateTime: string | null | undefined): string {
  if (!isoDateTime) {
    return '—';
  }
  const date = new Date(isoDateTime);
  if (Number.isNaN(date.getTime())) {
    return isoDateTime;
  }
  return date.toLocaleString('en-US', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
}

export function formatFrequency(freq: CouponFrequency): string {
  return COUPON_FREQUENCY_LABELS[freq] ?? freq;
}

export function formatDayCount(dcc: DayCountConvention): string {
  return DAY_COUNT_LABELS[dcc] ?? dcc;
}
