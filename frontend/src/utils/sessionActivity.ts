import type { SessionActivityItem } from '../types/api';

const STORAGE_KEY = 'bondiq.sessionActivity.v1';
const MAX_ITEMS = 25;
const LISTENERS = new Set<() => void>();

export function getSessionActivity(): SessionActivityItem[] {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return [];
    }
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as SessionActivityItem[]) : [];
  } catch {
    return [];
  }
}

export function recordSessionActivity(
  item: Omit<SessionActivityItem, 'id' | 'timestamp'>,
): SessionActivityItem {
  const entry: SessionActivityItem = {
    ...item,
    id: crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`,
    timestamp: new Date().toISOString(),
  };
  const next = [entry, ...getSessionActivity()].slice(0, MAX_ITEMS);
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore storage quota restrictions
  }
  LISTENERS.forEach((listener) => listener());
  return entry;
}

export function subscribeSessionActivity(listener: () => void): () => void {
  LISTENERS.add(listener);
  return () => {
    LISTENERS.delete(listener);
  };
}
