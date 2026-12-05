import type { CreateBondRequest } from './bond';

export interface AnalyticsRequest {
  bondId?: string;
  bond?: CreateBondRequest;
  settlementDate?: string;
  yield: number;
}

export interface DurationResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  settlementDate: string;
  yield: number;
  cleanPrice: number;
  dirtyPrice: number;
  macaulayDuration: number;
  modifiedDuration: number;
  pv01: number;
}

export interface ConvexityResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  settlementDate: string;
  yield: number;
  cleanPrice: number;
  dirtyPrice: number;
  modifiedDuration: number;
  convexity: number;
}

export interface SensitivityRequest {
  bondId?: string;
  bond?: CreateBondRequest;
  settlementDate?: string;
  yield: number;
  shockBpsList?: number[];
}

export interface SensitivityPoint {
  shockBps: number;
  shockedYield: number;
  cleanPrice: number;
  dirtyPrice: number;
  priceChange: number;
  percentageChange: number;
  taylorApproximatedChange: number;
}

export interface SensitivityResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  settlementDate: string;
  baseYield: number;
  baseCleanPrice: number;
  baseDirtyPrice: number;
  modifiedDuration: number;
  convexity: number;
  scenarios: SensitivityPoint[];
}
