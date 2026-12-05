import { apiClient } from './api';
import type { BulkPriceRequest, BulkPriceResponse } from '../types/bulk';

export const bulkPricingService = {
  async priceBulk(payload: BulkPriceRequest): Promise<BulkPriceResponse> {
    const response = await apiClient.post<BulkPriceResponse>(
      '/api/v1/pricing/bulk',
      payload,
    );
    return response.data;
  },
};
