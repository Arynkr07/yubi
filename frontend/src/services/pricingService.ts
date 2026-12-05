import { apiClient } from './api';
import type {
  PriceBondRequest,
  PriceBondResponse,
  YieldToMaturityRequest,
  YieldToMaturityResponse,
} from '../types/pricing';

export const pricingService = {
  async priceBond(payload: PriceBondRequest): Promise<PriceBondResponse> {
    const response = await apiClient.post<PriceBondResponse>(
      '/api/v1/pricing/price',
      payload,
    );
    return response.data;
  },

  async solveYieldToMaturity(
    payload: YieldToMaturityRequest,
  ): Promise<YieldToMaturityResponse> {
    const response = await apiClient.post<YieldToMaturityResponse>(
      '/api/v1/pricing/yield-to-maturity',
      payload,
    );
    return response.data;
  },
};
