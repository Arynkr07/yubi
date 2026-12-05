import type { CashFlowValuation } from './pricing';

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  errorCode: string;
  message: string;
  path: string;
  fieldErrors: Record<string, string>;
}

export interface ActuatorHealthResponse {
  status: 'UP' | 'DOWN' | 'OUT_OF_SERVICE' | 'UNKNOWN';
  components?: Record<
    string,
    {
      status: string;
      details?: Record<string, unknown>;
    }
  >;
}

export interface SessionActivityItem {
  id: string;
  timestamp: string;
  operation: 'PRICE' | 'YTM' | 'BULK' | 'DURATION' | 'CONVEXITY' | 'SENSITIVITY';
  bondLabel: string;
  currency?: string;
  summary: string;
  status: 'SUCCESS' | 'FAILED';
  yieldSource?: string;
  curveSnapshot?: {
    label: string;
    currency: string;
    points: CashFlowValuation[];
  };
}
