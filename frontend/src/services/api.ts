import axios, { AxiosError } from 'axios';
import type { ActuatorHealthResponse, ApiErrorResponse } from '../types/api';

const rawConfiguredBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();

// Empty baseURL routes through Vite dev proxy (/api & /actuator -> http://localhost:8080) when no explicit URL is set.
export const API_BASE_URL = rawConfiguredBaseUrl ?? '';
export const DISPLAY_API_TARGET = rawConfiguredBaseUrl || 'http://localhost:8080 (via Vite proxy)';

export const BULK_MAX_BATCH_SIZE = Number(import.meta.env.VITE_BULK_MAX_BATCH_SIZE || 1000);

export class ApiClientError extends Error {
  public readonly status: number;
  public readonly errorCode: string;
  public readonly fieldErrors: Record<string, string>;
  public readonly path?: string;
  public readonly isNetworkError: boolean;

  constructor(options: {
    message: string;
    status: number;
    errorCode: string;
    fieldErrors?: Record<string, string>;
    path?: string;
    isNetworkError?: boolean;
  }) {
    super(options.message);
    this.name = 'ApiClientError';
    this.status = options.status;
    this.errorCode = options.errorCode;
    this.fieldErrors = options.fieldErrors ?? {};
    this.path = options.path;
    this.isNetworkError = Boolean(options.isNetworkError);
  }
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

export function normalizeApiError(error: unknown): ApiClientError {
  if (error instanceof ApiClientError) {
    return error;
  }

  if (axios.isAxiosError(error)) {
    const axiosErr = error as AxiosError<ApiErrorResponse>;
    if (!axiosErr.response) {
      const targetHint = rawConfiguredBaseUrl
        ? `Check that the backend is running at ${rawConfiguredBaseUrl} and CORS allows this origin.`
        : 'Check that the backend is running on port 8080.';
      return new ApiClientError({
        message:
          axiosErr.code === 'ECONNABORTED'
            ? 'Request timed out waiting for the pricing engine.'
            : `Unable to reach Bond Pricing Engine API. ${targetHint}`,
        status: 0,
        errorCode: axiosErr.code === 'ECONNABORTED' ? 'REQUEST_TIMEOUT' : 'NETWORK_ERROR',
        isNetworkError: true,
      });
    }

    const data = axiosErr.response.data;
    const status = axiosErr.response.status;
    if (data && typeof data === 'object' && 'message' in data) {
      return new ApiClientError({
        message: data.message || `Request failed with HTTP ${status}`,
        status: data.status ?? status,
        errorCode: data.errorCode || `HTTP_${status}`,
        fieldErrors: data.fieldErrors ?? {},
        path: data.path,
      });
    }

    return new ApiClientError({
      message: axiosErr.message || `Request failed with HTTP ${status}`,
      status,
      errorCode: `HTTP_${status}`,
    });
  }

  if (error instanceof Error) {
    return new ApiClientError({
      message: error.message,
      status: 0,
      errorCode: 'CLIENT_ERROR',
    });
  }

  return new ApiClientError({
    message: 'An unexpected error occurred.',
    status: 0,
    errorCode: 'UNKNOWN_ERROR',
  });
}

apiClient.interceptors.response.use(
  (response) => response,
  (error) => Promise.reject(normalizeApiError(error)),
);

export async function checkApiHealth(): Promise<ActuatorHealthResponse> {
  const response = await apiClient.get<ActuatorHealthResponse>('/actuator/health');
  return response.data;
}
