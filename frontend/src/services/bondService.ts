import { apiClient } from './api';
import type {
  BondResponse,
  CashFlowScheduleResponse,
  CreateBondRequest,
} from '../types/bond';

export const bondService = {
  async listBonds(): Promise<BondResponse[]> {
    const response = await apiClient.get<BondResponse[]>('/api/v1/bonds');
    return response.data;
  },

  async getBond(id: string): Promise<BondResponse> {
    const response = await apiClient.get<BondResponse>(`/api/v1/bonds/${id}`);
    return response.data;
  },

  async createBond(payload: CreateBondRequest): Promise<BondResponse> {
    const response = await apiClient.post<BondResponse>('/api/v1/bonds', payload);
    return response.data;
  },

  async getBondCashFlows(id: string): Promise<CashFlowScheduleResponse> {
    const response = await apiClient.get<CashFlowScheduleResponse>(
      `/api/v1/bonds/${id}/cashflows`,
    );
    return response.data;
  },
};
