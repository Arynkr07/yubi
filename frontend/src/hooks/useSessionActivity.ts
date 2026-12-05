import { useEffect, useState } from 'react';
import type { SessionActivityItem } from '../types/api';
import {
  getSessionActivity,
  subscribeSessionActivity,
} from '../utils/sessionActivity';

export function useSessionActivity() {
  const [items, setItems] = useState<SessionActivityItem[]>(() =>
    getSessionActivity(),
  );

  useEffect(() => {
    return subscribeSessionActivity(() => {
      setItems(getSessionActivity());
    });
  }, []);

  return items;
}
