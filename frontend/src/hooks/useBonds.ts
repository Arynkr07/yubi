import { useCallback, useEffect, useState } from 'react';
import { bondService } from '../services/bondService';
import { ApiClientError } from '../services/api';
import type { BondResponse } from '../types/bond';

export function useBonds() {
  const [bonds, setBonds] = useState<BondResponse[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<ApiClientError | null>(null);

  const fetchBonds = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await bondService.listBonds();
      setBonds(data);
    } catch (err) {
      setError(
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Failed to load registered bonds',
              status: 0,
              errorCode: 'FETCH_BONDS_ERROR',
            }),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchBonds();
  }, [fetchBonds]);

  return { bonds, loading, error, reload: fetchBonds };
}
