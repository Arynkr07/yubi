import type { PriceBondRequest, PriceBondResponse } from './pricing';

export type BulkItemStatus = 'SUCCESS' | 'FAILED';

export interface BulkPriceRequest {
  items: PriceBondRequest[];
  persistResults?: boolean;
}

export interface BulkPriceItemResult {
  index: number;
  bondId: string | null;
  bondCode: string | null;
  status: BulkItemStatus;
  pricing: PriceBondResponse | null;
  errorCode: string | null;
  errorMessage: string | null;
}

export interface BulkPriceResponse {
  totalItems: number;
  successCount: number;
  failureCount: number;
  concurrencyLevel: number;
  executionTimeMs: number;
  results: BulkPriceItemResult[];
}
