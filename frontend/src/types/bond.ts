export type CouponFrequency =
  | 'ANNUAL'
  | 'SEMIANNUAL'
  | 'QUARTERLY'
  | 'MONTHLY'
  | 'ZERO';

export type DayCountConvention =
  | 'ACT_ACT_ISDA'
  | 'ACT_360'
  | 'ACT_365_FIXED'
  | 'THIRTY_360_US'
  | 'THIRTY_E_360';

export interface CreateBondRequest {
  bondCode?: string;
  faceValue: number;
  couponRate: number;
  couponFrequency: CouponFrequency;
  issueDate: string;
  maturityDate: string;
  settlementDate: string;
  currency: string;
  dayCountConvention: DayCountConvention;
  redemptionValue?: number;
  firstCouponDate?: string;
  penultimateCouponDate?: string;
}

export interface BondResponse {
  id: string;
  bondCode: string | null;
  faceValue: number;
  couponRate: number;
  couponFrequency: CouponFrequency;
  issueDate: string;
  maturityDate: string;
  settlementDate: string;
  currency: string;
  dayCountConvention: DayCountConvention;
  redemptionValue: number;
  firstCouponDate: string | null;
  penultimateCouponDate: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CashFlowItem {
  periodNumber: number;
  accrualStartDate: string;
  accrualEndDate: string;
  paymentDate: string;
  couponAmount: number;
  principalAmount: number;
  totalAmount: number;
  irregularPeriod: boolean;
}

export interface CashFlowScheduleResponse {
  bondId: string | null;
  bondCode: string | null;
  currency: string;
  couponFrequency: CouponFrequency;
  dayCountConvention: DayCountConvention;
  issueDate: string;
  maturityDate: string;
  totalPeriods: number;
  totalCoupons: number;
  totalPrincipal: number;
  totalCashFlows: number;
  cashFlows: CashFlowItem[];
}
