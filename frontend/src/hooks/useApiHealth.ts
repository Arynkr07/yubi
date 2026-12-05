import { useCallback, useEffect, useState } from 'react';
import { checkApiHealth } from '../services/api';
import type { ActuatorHealthResponse } from '../types/api';

export type ApiConnectionStatus = 'checking' | 'connected' | 'disconnected';

export function useApiHealth(pollIntervalMs = 30000) {
  const [status, setStatus] = useState<ApiConnectionStatus>('checking');
  const [health, setHealth] = useState<ActuatorHealthResponse | null>(null);
  const [lastCheckedAt, setLastCheckedAt] = useState<string | null>(null);

  const refreshHealth = useCallback(async () => {
    try {
      const data = await checkApiHealth();
      setHealth(data);
      setStatus(data.status === 'UP' ? 'connected' : 'disconnected');
      setLastCheckedAt(new Date().toISOString());
    } catch {
      setHealth(null);
      setStatus('disconnected');
      setLastCheckedAt(new Date().toISOString());
    }
  }, []);

  useEffect(() => {
    void refreshHealth();
    const timer = window.setInterval(() => {
      void refreshHealth();
    }, pollIntervalMs);
    return () => window.clearInterval(timer);
  }, [pollIntervalMs, refreshHealth]);

  return { status, health, lastCheckedAt, refreshHealth };
}
