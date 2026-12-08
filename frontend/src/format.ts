const inr = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 });

export const rupees = (n: number | null | undefined) => (n == null ? '-' : `₹${inr.format(n)}`);

export const lakh = (n: number) => `₹${(n / 100000).toFixed(2).replace(/\.?0+$/, '')}L`;

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** "2026-04" -> "Apr 2026" */
export const monthLabel = (ym: string) => {
  const [y, m] = ym.split('-').map(Number);
  return `${MONTHS[m - 1]} ${y}`;
};

/** Adds n months to "YYYY-MM". */
export function addMonths(ym: string, n: number): string {
  const [y, m] = ym.split('-').map(Number);
  const total = y * 12 + (m - 1) + n;
  return `${Math.floor(total / 12)}-${String((total % 12) + 1).padStart(2, '0')}`;
}

/** Period starts between start and end, stepping 1 or 3 months (mirrors the backend planner). */
export function periodStarts(start: string, end: string, step: number): string[] {
  if (!start || !end || end < start) return [];
  const out: string[] = [];
  for (let cur = start; cur <= end && out.length < 24; cur = addMonths(cur, step)) out.push(cur);
  return out;
}

/** Day d of month "YYYY-MM", clamped to the month's length. */
export function dayOf(ym: string, d: number): string {
  const [y, m] = ym.split('-').map(Number);
  const last = new Date(Date.UTC(y, m, 0)).getUTCDate();
  return `${ym}-${String(Math.min(Math.max(d, 1), last)).padStart(2, '0')}`;
}
