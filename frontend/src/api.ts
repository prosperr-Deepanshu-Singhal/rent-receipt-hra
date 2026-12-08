import type {
  AdminLead, ExtractResponse, HraResponse, PaymentRow, RentForm, RulesResponse, ValidationResponse, VerifyResponse,
} from './types';

export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string,
              public fieldErrors: { field: string; message: string }[] = []) {
    super(message);
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(path, init);
  if (!res.ok) {
    let body: { code?: string; message?: string; fieldErrors?: { field: string; message: string }[] } = {};
    try { body = await res.json(); } catch { /* not JSON */ }
    const fallback =
      res.status === 504 ? 'This took too long. Please try again, or fill in the form by hand.'
      : res.status === 413 ? 'The file is too big. Upload a file under 10 MB.'
      : res.status === 502 || res.status === 503 ? 'The server is starting up or busy. Please try again in a moment.'
      : 'Something went wrong. Please try again.';
    throw new ApiError(res.status, body.code ?? 'ERROR', body.message ?? fallback, body.fieldErrors ?? []);
  }
  const type = res.headers.get('content-type') ?? '';
  return (type.includes('application/json') ? res.json() : res.blob()) as Promise<T>;
}

const json = (body: unknown): RequestInit => ({
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(body),
});

/** Converts form strings into the backend's request shape. */
export function toRentRequest(f: RentForm, payments: PaymentRow[]) {
  const num = (s: string) => (s.trim() === '' ? null : Number(s));
  return {
    ...f,
    monthlyRent: num(f.monthlyRent),
    agreementRent: num(f.agreementRent),
    landlordPan: f.landlordPan.trim().toUpperCase() || null,
    startMonth: f.startMonth || null,
    endMonth: f.endMonth || null,
    payments: payments
      .filter((p) => p.paidOn || p.reference.trim())
      .map((p) => ({ periodStart: p.periodStart, paidOn: p.paidOn || null, reference: p.reference.trim() || null })),
  };
}

export const api = {
  createSession: () => request<{ sessionId: string }>('/api/sessions', { method: 'POST' }),
  rules: () => request<RulesResponse>('/api/config/rules'),
  isMetro: (city: string, date?: string) =>
    request<{ metro: boolean }>(`/api/config/metro?city=${encodeURIComponent(city)}${date ? `&date=${date}` : ''}`),
  validate: (body: unknown) => request<ValidationResponse>('/api/receipts/validate', json(body)),
  saveRent: (sessionId: string, body: unknown) =>
    request<{ receipts: { receiptNo: string }[]; stampsNeeded: number }>(`/api/sessions/${sessionId}/rent`, json(body)),
  hra: (body: unknown) => request<HraResponse>('/api/hra/calculate', json(body)),
  lead: (body: unknown) => request<{ leadId: string; canDownload: boolean }>('/api/leads', json(body)),
  pdf: (sessionId: string) => request<Blob>(`/api/receipts/${sessionId}/pdf`),
  verify: (no: string) => request<VerifyResponse>(`/api/verify/${encodeURIComponent(no)}`),
  extract: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return request<ExtractResponse>('/api/extract', { method: 'POST', body: fd });
  },
};

/** Admin calls send HTTP Basic credentials kept in memory only. */
export function adminApi(username: string, password: string) {
  const auth = { Authorization: 'Basic ' + btoa(`${username}:${password}`) };
  const qs = (minScore: string, type: string) => {
    const p = new URLSearchParams();
    if (minScore) p.set('minScore', minScore);
    if (type) p.set('type', type);
    return p.toString();
  };
  return {
    me: () => request<{ username: string }>('/admin/api/me', { headers: auth }),
    leads: (minScore: string, type: string) =>
      request<AdminLead[]>(`/admin/api/leads?${qs(minScore, type)}`, { headers: auth }),
    csv: (minScore: string, type: string) =>
      request<Blob>(`/admin/api/leads/export.csv?${qs(minScore, type)}`, { headers: auth }),
    funnel: () => request<Record<string, number>>('/admin/api/funnel', { headers: auth }),
  };
}

export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
