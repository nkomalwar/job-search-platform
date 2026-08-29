import type { Priority, Stage } from '../api/types';

/** Human-readable relative-ish timestamp (kept simple — no date lib). */
export function formatInstant(iso: string): string {
  const d = new Date(iso);
  return d.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatMillis(ms: number): string {
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(2)} s`;
}

type MuiColor = 'default' | 'primary' | 'secondary' | 'success' | 'warning' | 'error' | 'info';

export function priorityColor(p: Priority): MuiColor {
  switch (p) {
    case 'HIGH':
      return 'error';
    case 'MEDIUM':
      return 'warning';
    case 'LOW':
      return 'info';
    default:
      return 'default';
  }
}

export function stageColor(s: Stage): MuiColor {
  switch (s) {
    case 'OFFER':
      return 'success';
    case 'REJECTED':
      return 'error';
    case 'INTERVIEW':
      return 'secondary';
    case 'APPLIED':
      return 'primary';
    case 'DRAFT_READY':
      return 'warning';
    default:
      return 'default';
  }
}

export function scoreColor(score: number): MuiColor {
  if (score >= 80) return 'success';
  if (score >= 60) return 'warning';
  return 'default';
}

/** Compact annual money, e.g. 180000 → "$180k" (currency symbol best-effort). */
export function formatMoney(amount: number, currency?: string | null): string {
  const symbol =
    currency === 'EUR' ? '€' : currency === 'GBP' ? '£' : currency === 'USD' || !currency ? '$' : '';
  const suffix = symbol ? '' : currency ? ` ${currency}` : '';
  if (amount >= 1000) return `${symbol}${Math.round(amount / 1000)}k${suffix}`;
  return `${symbol}${amount.toLocaleString()}${suffix}`;
}

export const prettyStage = (s: string) =>
  s
    .toLowerCase()
    .split('_')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
