import { apiClient } from './api';
import type {
  AnalyticsRequest,
  ConvexityResponse,
  DurationResponse,
  SensitivityRequest,
  SensitivityResponse,
} from '../types/analytics';

export const analyticsService = {
  async calculateDuration(payload: AnalyticsRequest): Promise<DurationResponse> {
    const response = await apiClient.post<DurationResponse>(
      '/api/v1/analytics/duration',
      payload,
    );
    return response.data;
  },

  async calculateConvexity(payload: AnalyticsRequest): Promise<ConvexityResponse> {
    const response = await apiClient.post<ConvexityResponse>(
      '/api/v1/analytics/convexity',
      payload,
    );
    return response.data;
  },

  async calculateSensitivity(
    payload: SensitivityRequest,
  ): Promise<SensitivityResponse> {
    const response = await apiClient.post<SensitivityResponse>(
      '/api/v1/analytics/sensitivity',
      payload,
    );
    return response.data;
  },
};
