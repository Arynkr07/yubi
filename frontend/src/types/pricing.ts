import type { CreateBondRequest } from './bond';
import type { DayCountConvention } from './bond';

export type PriceType = 'CLEAN' | 'DIRTY';

export interface YieldCurvePoint {
  tenorYears: number;
  rate: number;
}

export interface PriceBondRequest {
  bondId?: string;
  bond?: CreateBondRequest;
  settlementDate?: string;
  yield?: number;
  snapshotId?: string;
  yieldCurve?: YieldCurvePoint[];
}

export interface CashFlowValuation {
  periodNumber: number;
  paymentDate: string;
  yearFraction: number;
  couponAmount: number;
  principalAmount: number;
  totalCashFlow: number;
  discountRate: number;
  discountFactor: number;
  presentValue: number;
}

export interface PriceBondResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  settlementDate: string;
  dayCountConvention: DayCountConvention;
  yieldSource: string;
  yieldApplied: number | null;
  cleanPrice: number;
  dirtyPrice: number;
  accruedInterest: number;
  pricePer100: number;
  dirtyPricePer100: number;
  cashFlowValuations: CashFlowValuation[];
}

export interface YieldToMaturityRequest {
  bondId?: string;
  bond?: CreateBondRequest;
  settlementDate?: string;
  targetPrice: number;
  priceType?: PriceType;
  initialGuess?: number;
  tolerance?: number;
  maxIterations?: number;
}

export interface YieldToMaturityResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  settlementDate: string;
  dayCountConvention: DayCountConvention;
  targetPriceType: PriceType;
  targetPrice: number;
  yieldToMaturity: number;
  impliedCleanPrice: number;
  impliedDirtyPrice: number;
  accruedInterest: number;
  iterations: number;
  converged: boolean;
  residualPriceError: number;
}
