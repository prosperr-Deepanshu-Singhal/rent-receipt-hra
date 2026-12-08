import { useState } from 'react';
import { adminApi, ApiError, downloadBlob } from '../api';
import { rupees } from '../format';
import type { AdminLead } from '../types';

const TYPE_LABEL: Record<string, string> = {
  RENTAL_AGREEMENT: 'Rental agreement',
  TAX_PLANNING: 'Tax planning',
  HIGH_VALUE_TDS: 'High value (TDS)',
};

/** Internal leads page for sales. Credentials stay in memory; a page reload logs out. */
export default function AdminPage() {
  const [user, setUser] = useState('');
  const [pass, setPass] = useState('');
  const [client, setClient] = useState<ReturnType<typeof adminApi> | null>(null);
  const [leads, setLeads] = useState<AdminLead[]>([]);
  const [funnel, setFunnel] = useState<Record<string, number>>({});
  const [minScore, setMinScore] = useState('');
  const [type, setType] = useState('');
  const [error, setError] = useState('');

  async function load(c = client, ms = minScore, t = type) {
    if (!c) return;
    try {
      const [l, f] = await Promise.all([c.leads(ms, t), c.funnel()]);
      setLeads(l);
      setFunnel(f);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Could not load leads');
    }
  }

  async function login(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    const c = adminApi(user, pass);
    try {
      await c.me();
      setClient(c);
      setPass('');
      await load(c);
    } catch {
      setError('Wrong username or password');
    }
  }

  if (!client) {
    return (
      <form className="card" onSubmit={login} style={{ maxWidth: 420 }}>
        <h1>Leads login</h1>
        <p className="sub">Internal page for the sales team.</p>
        <label className="field">Username<input value={user} onChange={(e) => setUser(e.target.value)} /></label>
        <label className="field" style={{ marginTop: 10 }}>Password
          <input type="password" value={pass} onChange={(e) => setPass(e.target.value)} />
        </label>
        <div className="actions"><button type="submit">Log in</button>{error && <span className="err">{error}</span>}</div>
      </form>
    );
  }

  return (
    <>
      <h1>Leads</h1>
      <div className="stats">
        <div className="stat"><b>{funnel.VISIT ?? 0}</b><span>Visits</span></div>
        <div className="stat"><b>{funnel.RECEIPTS_PREVIEWED ?? 0}</b><span>Filled rent details</span></div>
        <div className="stat"><b>{funnel.LEAD_CREATED ?? 0}</b><span>Leads</span></div>
        <div className="stat"><b>{funnel.PDF_DOWNLOADED ?? 0}</b><span>Downloads</span></div>
      </div>

      <div className="filters">
        <label className="field">Minimum score
          <input type="number" min="0" style={{ width: 120 }} value={minScore} onChange={(e) => setMinScore(e.target.value)} />
        </label>
        <label className="field">Lead type
          <select value={type} onChange={(e) => setType(e.target.value)}>
            <option value="">All</option>
            {Object.entries(TYPE_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
        <button type="button" onClick={() => load()}>Apply</button>
        <button type="button" className="secondary"
                onClick={async () => downloadBlob(await client.csv(minScore, type), 'leads.csv')}>Export CSV</button>
      </div>
      {error && <div className="notice error">{error}</div>}

      <div className="card" style={{ padding: 0, overflowX: 'auto' }}>
        <table>
          <thead>
            <tr><th>Score</th><th>Name</th><th>Contact</th><th>Type</th><th>Reasons</th><th>Rent</th><th>Created</th></tr>
          </thead>
          <tbody>
            {leads.length === 0 && <tr><td colSpan={7}>No leads match these filters.</td></tr>}
            {leads.map((l) => (
              <tr key={l.id}>
                <td><b>{l.score}</b></td>
                <td>{l.name}{l.city && <div className="sub" style={{ margin: 0 }}>{l.city}</div>}</td>
                <td>{l.phone ?? ''}{l.email && <div>{l.email}</div>}</td>
                <td>{l.leadTypes.map((t) => <span key={t} className="badge blue">{TYPE_LABEL[t] ?? t}</span>)}</td>
                <td><ul style={{ margin: 0, paddingLeft: 16 }}>{l.reasons.map((r) => <li key={r}>{r}</li>)}</ul></td>
                <td>{l.monthlyRent != null ? `${rupees(l.monthlyRent)}/mo` : '-'}
                  {l.landlordPan && <div className="sub" style={{ margin: 0 }}>PAN {l.landlordPan}</div>}</td>
                <td>{new Date(l.createdAt).toLocaleDateString('en-IN')}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
