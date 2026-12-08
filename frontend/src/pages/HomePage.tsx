import { useEffect, useMemo, useRef, useState } from 'react';
import { api, ApiError, downloadBlob, toRentRequest } from '../api';
import { periodStarts, rupees } from '../format';
import type { ExtractResponse, PaymentRow, RentForm, RulesResponse, ValidationResponse } from '../types';
import UploadCard from '../components/UploadCard';
import RentFormSection from '../components/RentFormSection';
import PaymentSection from '../components/PaymentSection';
import HraCard from '../components/HraCard';

const EMPTY: RentForm = {
  tenantName: '', landlordName: '', landlordAddress: '', monthlyRent: '', startMonth: '', endMonth: '', city: '',
  landlordPan: '', landlordNoPan: false, landlordRelationship: 'NONE', paymentMode: 'UPI', frequency: 'MONTHLY',
  hasAgreement: false, aiExtracted: false, agreementRent: '',
};

function storedSession(): string | null {
  try { return sessionStorage.getItem('rr-session'); } catch { return null; }
}

export default function HomePage() {
  const [sessionId, setSessionId] = useState<string | null>(storedSession());
  const [rules, setRules] = useState<RulesResponse | null>(null);
  const [form, setForm] = useState<RentForm>(EMPTY);
  const [rows, setRows] = useState<PaymentRow[]>([]);
  const [validation, setValidation] = useState<ValidationResponse | null>(null);
  const [serverErrors, setServerErrors] = useState<{ field: string; message: string }[]>([]);
  const [showAllErrors, setShowAllErrors] = useState(false);
  const [metro, setMetro] = useState<boolean | null>(null);
  const [start, setStart] = useState<'upload' | 'manual'>('manual');

  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [consent, setConsent] = useState(false);
  const [declaration, setDeclaration] = useState(false);
  const [busy, setBusy] = useState(false);
  const [leadError, setLeadError] = useState('');
  const [done, setDone] = useState<{ count: number; stamps: number } | null>(null);
  const leadRef = useRef<HTMLDivElement>(null);

  // Start an anonymous session and load the rule values (thresholds, metro list, whether AI is on).
  useEffect(() => {
    api.rules().then(setRules).catch(() => setRules({ thresholds: {}, metroCities: [], aiEnabled: false }));
    if (!sessionId) {
      api.createSession().then(({ sessionId: id }) => {
        setSessionId(id);
        try { sessionStorage.setItem('rr-session', id); } catch { /* storage unavailable */ }
      }).catch(() => undefined);
    }
  }, []); // eslint-disable-line

  const set = <K extends keyof RentForm>(key: K, value: RentForm[K]) => {
    setForm((f) => ({ ...f, [key]: value }));
    setDone(null);
  };

  // Keep one payment row per receipt period, keeping anything already typed.
  const starts = useMemo(
    () => periodStarts(form.startMonth, form.endMonth, form.frequency === 'QUARTERLY' ? 3 : 1),
    [form.startMonth, form.endMonth, form.frequency],
  );
  useEffect(() => {
    setRows((old) => starts.map((s) => old.find((r) => r.periodStart === s) ?? { periodStart: s, paidOn: '', reference: '' }));
  }, [starts]);

  // Re-check as the user types (debounced), so the PAN prompt and warnings appear right away.
  useEffect(() => {
    if (!form.monthlyRent || !form.startMonth || !form.endMonth) { setValidation(null); return; }
    const t = setTimeout(() => {
      api.validate(toRentRequest(form, rows)).then(setValidation).catch(() => undefined);
    }, 400);
    return () => clearTimeout(t);
  }, [form, rows]);

  // Suggest metro / non-metro for the HRA calculator from the city and the rent period.
  useEffect(() => {
    if (!form.city.trim()) return;
    const t = setTimeout(() => {
      api.isMetro(form.city.trim(), form.startMonth ? `${form.startMonth}-01` : undefined)
        .then((r) => setMetro(r.metro)).catch(() => undefined);
    }, 500);
    return () => clearTimeout(t);
  }, [form.city, form.startMonth]);

  const errorFor = (field: string) => {
    const all = [...serverErrors, ...(validation?.errors ?? [])];
    const hit = all.find((e) => e.field === field);
    if (!hit) return undefined;
    // While typing, only show errors that matter right away; show everything after "Check".
    if (showAllErrors || field === 'landlordPan' || field.startsWith('payments') || field === 'endMonth' || field === 'monthlyRent') {
      return hit.message;
    }
    return undefined;
  };

  function onExtracted(d: ExtractResponse) {
    setForm((f) => ({
      ...f,
      tenantName: d.tenantName ?? f.tenantName,
      landlordName: d.landlordName ?? f.landlordName,
      landlordAddress: d.landlordAddress ?? f.landlordAddress,
      monthlyRent: d.monthlyRent != null ? String(d.monthlyRent) : f.monthlyRent,
      agreementRent: d.monthlyRent != null ? String(d.monthlyRent) : f.agreementRent,
      startMonth: d.startMonth ?? f.startMonth,
      city: d.city ?? f.city,
      hasAgreement: true,
      aiExtracted: true,
    }));
  }

  async function checkDetails() {
    setShowAllErrors(true);
    setServerErrors([]);
    try {
      const v = await api.validate(toRentRequest(form, rows));
      setValidation(v);
      if (v.ok) leadRef.current?.scrollIntoView({ behavior: 'smooth' });
    } catch (e) {
      setLeadError(e instanceof ApiError ? e.message : 'Could not check details');
    }
  }

  async function getReceipts() {
    setLeadError('');
    if (!sessionId) { setLeadError('Still connecting, please try again in a moment'); return; }
    if (!name.trim()) { setLeadError('Enter your name'); return; }
    if (!phone.trim() && !email.trim()) { setLeadError('Enter a phone number or an email'); return; }
    if (!declaration) { setLeadError('Please confirm the rent details are true'); return; }
    if (!consent) { setLeadError('Please agree to be contacted to download your receipts'); return; }
    setBusy(true);
    try {
      const saved = await api.saveRent(sessionId, toRentRequest(form, rows));
      await api.lead({ sessionId, name, phone, email, consent, declaration });
      const pdf = await api.pdf(sessionId);
      downloadBlob(pdf, 'rent-receipts.pdf');
      setDone({ count: saved.receipts.length, stamps: saved.stampsNeeded });
    } catch (e) {
      if (e instanceof ApiError && e.fieldErrors.length) {
        setServerErrors(e.fieldErrors);
        setShowAllErrors(true);
        setLeadError('Please fix the highlighted fields above.');
      } else {
        setLeadError(e instanceof ApiError ? e.message : 'Something went wrong. Please try again.');
      }
    } finally {
      setBusy(false);
    }
  }

  const v = validation;
  const generalErrors = showAllErrors ? (v?.errors ?? []).filter((e) => !['landlordPan'].includes(e.field)) : [];

  const go = (id: string) => document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });

  return (
    <>
      <div className="hero-wrap">
        <div className="container hero">
          <div>
            <h1>Rent receipts your HR will accept.</h1>
            <p className="tagline"><b>Free for every salaried renter.</b> Correct receipts as one PDF, plus your HRA saving worked out.</p>
            <div className="hero-lists">
              <div>
                <p className="eyebrow">Included free</p>
                <div className="feature"><span className="icon-tile">🧾</span>Monthly or quarterly receipts</div>
                <div className="feature"><span className="icon-tile">🪪</span>Landlord PAN check</div>
                <div className="feature"><span className="icon-tile">🧮</span>HRA calculator</div>
              </div>
              <div>
                <p className="eyebrow">Also built in</p>
                <div className="feature"><span className="icon-tile">✨</span>AI fills it from your agreement</div>
                <div className="feature"><span className="icon-tile">🔎</span>QR code HR can verify</div>
                <div className="feature"><span className="icon-tile">✍️</span>UTR, cheque and stamp guidance</div>
              </div>
            </div>
          </div>

          <div className="card" style={{ marginBottom: 0 }}>
            <div className="card-head">
              <span className="icon-tile" aria-hidden="true">📝</span>
              <div>
                <h2>Create your receipts</h2>
                <p className="sub">Preview before you download. Takes about 2 minutes.</p>
              </div>
            </div>
            <span className="label">How do you want to start?</span>
            <div className="tiles">
              {([['upload', 'Upload agreement', 'AI fills the form'], ['manual', 'Fill it in myself', 'No agreement needed']] as const).map(([k, title, sub]) => (
                <label key={k} className={`tile${start === k ? ' on' : ''}`}>
                  <input type="radio" name="start" checked={start === k} onChange={() => setStart(k)} />
                  <span className="dot" />
                  <span className="t-title">{title}</span>
                  <span className="t-sub">{sub}</span>
                </label>
              ))}
            </div>
            <div className="actions">
              <button type="button" className="block" onClick={() => go(start === 'upload' ? 'upload' : 'details')}>
                Create Receipts →
              </button>
            </div>
            <div style={{ textAlign: 'center', marginTop: 14 }}>
              <button type="button" className="link" onClick={() => go('hra')}>Just want your HRA number? Use the calculator</button>
            </div>
          </div>
        </div>
      </div>

      <section className="block">
        <div className="container">
          <p className="eyebrow">Four steps</p>
          <h2 className="section-title">How it works.</h2>
          <div className="steps">
            {([['01', '🏠', 'Add your rent', 'Upload your agreement or type the details in.'],
               ['02', '🪪', 'Check PAN and payments', 'We flag a missing PAN and wrong months before you print.'],
               ['03', '🧮', 'See your HRA saving', 'The three amounts, and which one sets your exemption.'],
               ['04', '✍️', 'Download and sign', 'Print, get it signed, and hand it to HR.']] as const).map(([n, art, title, text]) => (
              <div className="step" key={n}>
                <span className="num">{n}</span>
                <div className="art" aria-hidden="true">{art}</div>
                <h3>{title}</h3>
                <p>{text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <div className="narrow">
        <UploadCard aiEnabled={rules?.aiEnabled ?? false} onExtracted={onExtracted} />

        <RentFormSection form={form} set={set} errorFor={errorFor}
                         panRequired={v?.panRequired ?? false} panReason={v?.panReason ?? null} />

        <PaymentSection form={form} rows={rows} setRows={setRows} errorFor={errorFor} />

        {v && v.warnings.length > 0 && (
          <div className="notice warn"><ul>{v.warnings.map((w) => <li key={w.field + w.message}>{w.message}</li>)}</ul></div>
        )}
        {generalErrors.length > 0 && (
          <div className="notice error">
            Please fix these first:
            <ul>{generalErrors.map((e) => <li key={e.field + e.message}>{e.message}</li>)}</ul>
          </div>
        )}
        {v?.ok && (
          <div className="notice ok">
            {v.preview.length} receipt{v.preview.length === 1 ? '' : 's'} ready · total rent {rupees(v.totalRent)}
            {v.preview.some((p) => p.stampRequired) &&
              ` · ${v.preview.filter((p) => p.stampRequired).length} need a ₹1 revenue stamp (cash above ₹5,000)`}
          </div>
        )}
        <div className="actions" style={{ marginTop: 4, marginBottom: 28 }}>
          <button type="button" className="secondary" onClick={checkDetails}>Check my details</button>
        </div>

        <HraCard sessionId={sessionId} defaultRent={form.monthlyRent} defaultMetro={metro} />

        <div className="card" ref={leadRef} id="download">
          <div className="card-head">
            <span className="icon-tile" aria-hidden="true">⬇️</span>
            <div>
              <h2>Download your receipts</h2>
              <p className="sub">We'll send tax tips and offers for rental agreements and tax planning. No spam.</p>
            </div>
          </div>
          <div className="grid">
            <label className="field">Your name<input value={name} onChange={(e) => setName(e.target.value)} /></label>
            <label className="field">Mobile number<input inputMode="tel" placeholder="10-digit mobile" value={phone}
                                                       onChange={(e) => setPhone(e.target.value)} /></label>
            <label className="field full">Email <small>Optional if you gave a mobile number</small>
              <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
            </label>
          </div>
          <label className="check">
            <input type="checkbox" checked={declaration} onChange={(e) => setDeclaration(e.target.checked)} />
            I confirm these details are true and match the rent I actually paid.
          </label>
          <label className="check">
            <input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} />
            I agree to be contacted by phone or email about rental agreements and tax planning.
          </label>
          <div className="actions">
            <button type="button" onClick={getReceipts} disabled={busy}>
              {busy ? 'Preparing PDF…' : 'Get my receipts (PDF) →'}
            </button>
            {leadError && <span className="err">{leadError}</span>}
          </div>
          {done && (
            <div className="notice ok">
              Downloaded {done.count} receipt{done.count === 1 ? '' : 's'}. Before giving them to HR:
              <ul>
                <li>Print them and get your landlord to sign{form.paymentMode === 'CASH' ? ' every receipt' : ' (optional for online payments)'}.</li>
                {form.paymentMode !== 'CASH' && <li>Write the UTR or cheque number by pen where the line is blank.</li>}
                {done.stamps > 0 && <li>Stick a ₹1 revenue stamp on {done.stamps} receipt{done.stamps === 1 ? '' : 's'} and have the landlord sign across it.</li>}
                <li>Keep your bank or UPI records and your rental agreement as proof.</li>
              </ul>
            </div>
          )}
        </div>
      </div>

    </>
  );
}
