'use client';

const KEY = 'booking.tracked';

export interface TrackedRef {
  id: string;
  kind: 'order' | 'booking' | 'payment';
  label?: string;
  createdAt: string;
}

function read(): TrackedRef[] {
  if (typeof window === 'undefined') return [];
  try {
    return JSON.parse(window.localStorage.getItem(KEY) ?? '[]') as TrackedRef[];
  } catch {
    return [];
  }
}

function write(items: TrackedRef[]) {
  if (typeof window === 'undefined') return;
  window.localStorage.setItem(KEY, JSON.stringify(items));
}

export function getTracked(kind?: TrackedRef['kind']): TrackedRef[] {
  const items = read().sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  return kind ? items.filter((i) => i.kind === kind) : items;
}

export function track(ref: TrackedRef) {
  const items = read().filter((i) => i.id !== ref.id);
  items.push(ref);
  write(items.slice(-50));
}

export function clearTracked() {
  write([]);
}
