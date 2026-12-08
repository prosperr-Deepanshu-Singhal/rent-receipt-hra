import MonthSelect from './MonthSelect';
import type { Frequency, PaymentMode, RentForm } from '../types';

interface Props {
  form: RentForm;
  set: <K extends keyof RentForm>(key: K, value: RentForm[K]) => void;
  errorFor: (field: string) => string | undefined;
  panRequired: boolean;
  panReason: string | null;
}

const MODES: { value: PaymentMode; label: string }[] = [
  { value: 'UPI', label: 'UPI' },
  { value: 'NEFT', label: 'NEFT' },
  { value: 'IMPS', label: 'IMPS' },
  { value: 'CHEQUE', label: 'Cheque' },
  { value: 'CASH', label: 'Cash' },
];

export default function RentFormSection({ form, set, errorFor, panRequired, panReason }: Props) {
  const text = (key: keyof RentForm, label: string, opts: { placeholder?: string; full?: boolean } = {}) => {
    const error = errorFor(key);
    return (
      <label className={`field${opts.full ? ' full' : ''}`}>
        {label}
        <input
          className={error ? 'invalid' : ''}
          value={form[key] as string}
          placeholder={opts.placeholder}
          onChange={(e) => set(key, e.target.value as never)}
        />
        {error && <span className="err">{error}</span>}
      </label>
    );
  };
  const panError = errorFor('landlordPan');

  return (
    <>
      <div className="card" id="details">
        <div className="card-head">
          <span className="icon-tile" aria-hidden="true">🏠</span>
          <div>
            <h2>Rent details</h2>
            <p className="sub">These go on every receipt. Use the same names and address as your rental agreement.</p>
          </div>
        </div>
        <div className="grid">
          {text('tenantName', 'Your name (tenant)', { placeholder: 'Rahul Sharma' })}
          {text('landlordName', 'Landlord name', { placeholder: 'Suresh Kumar' })}
          {text('landlordAddress', 'Address of the rented property', { full: true, placeholder: 'Flat 4B, 12 MG Road, Bengaluru 560001' })}
          {text('city', 'City', { placeholder: 'Bengaluru' })}
          <label className="field">
            Monthly rent (₹)
            <input type="number" min="1" inputMode="numeric" placeholder="25000"
                   className={errorFor('monthlyRent') ? 'invalid' : ''}
                   value={form.monthlyRent} onChange={(e) => set('monthlyRent', e.target.value)} />
            {errorFor('monthlyRent') && <span className="err">{errorFor('monthlyRent')}</span>}
          </label>
          <div className="field">
            From month
            <MonthSelect value={form.startMonth} onChange={(v) => set('startMonth', v)} invalid={!!errorFor('startMonth')} />
            {errorFor('startMonth') && <span className="err">{errorFor('startMonth')}</span>}
          </div>
          <div className="field">
            To month
            <MonthSelect value={form.endMonth} onChange={(v) => set('endMonth', v)} invalid={!!errorFor('endMonth')} />
            {errorFor('endMonth') && <span className="err">{errorFor('endMonth')}</span>}
          </div>

          <div className="full">
            <span className="label">How did you pay rent?</span>
            <div className="tiles compact">
              {MODES.map((m) => (
                <label key={m.value} className={`tile${form.paymentMode === m.value ? ' on' : ''}`}>
                  <input type="radio" name="mode" checked={form.paymentMode === m.value}
                         onChange={() => set('paymentMode', m.value)} />
                  <span className="t-title">{m.label}</span>
                </label>
              ))}
            </div>
          </div>

          <div className="full">
            <span className="label">Receipts</span>
            <div className="tiles">
              {([['MONTHLY', 'One per month', '12 receipts for a full year'], ['QUARTERLY', 'One per quarter', 'Fewer pages and stamps']] as [Frequency, string, string][]).map(([f, title, sub]) => (
                <label key={f} className={`tile${form.frequency === f ? ' on' : ''}`}>
                  <input type="radio" name="freq" checked={form.frequency === f} onChange={() => set('frequency', f)} />
                  <span className="dot" />
                  <span className="t-title">{title}</span>
                  <span className="t-sub">{sub}</span>
                </label>
              ))}
            </div>
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-head">
          <span className="icon-tile" aria-hidden="true">🪪</span>
          <div>
            <h2>Landlord details</h2>
            <p className="sub">Your employer needs the landlord's PAN once yearly rent crosses ₹1 lakh.</p>
          </div>
        </div>
        {panRequired && panReason && <div className="notice warn">{panReason}</div>}
        <div className="grid">
          <label className="field">
            Landlord PAN {panRequired ? '' : '(optional)'}
            <input className={panError ? 'invalid' : ''} value={form.landlordPan} maxLength={10} placeholder="ABCDE1234F"
                   disabled={form.landlordNoPan} onChange={(e) => set('landlordPan', e.target.value.toUpperCase())} />
            {panError && panError !== panReason && <span className="err">{panError}</span>}
          </label>
          <label className="field">
            Your relationship with the landlord
            <select value={form.landlordRelationship}
                    onChange={(e) => set('landlordRelationship', e.target.value as RentForm['landlordRelationship'])}>
              <option value="NONE">Not related</option>
              <option value="PARENT">Parent</option>
              <option value="SPOUSE">Spouse</option>
              <option value="SIBLING">Sibling</option>
              <option value="OTHER_RELATIVE">Other relative</option>
            </select>
            <small>Needed for Form 124, your HRA declaration to your employer</small>
          </label>
          <label className="check full">
            <input type="checkbox" checked={form.landlordNoPan}
                   onChange={(e) => { set('landlordNoPan', e.target.checked); if (e.target.checked) set('landlordPan', ''); }} />
            My landlord doesn't have a PAN (you'll need their written declaration and Form 60)
          </label>
          <label className="check full" style={{ marginTop: 0 }}>
            <input type="checkbox" checked={form.hasAgreement} onChange={(e) => set('hasAgreement', e.target.checked)} />
            I have a rental agreement for this house
          </label>
        </div>
        {form.landlordRelationship !== 'NONE' && (
          <div className="notice info">
            Paying rent to a relative is allowed, but they must show this rent as income in their own tax return.
          </div>
        )}
        {!form.hasAgreement && (
          <div className="notice info">
            No rental agreement? HR or the tax department may ask for one.{' '}
            <a className="textlink" href="https://www.prosperr.io/create-rent-agreement-online/bengaluru" target="_blank" rel="noreferrer">
              Create one online with Prosperr
            </a>
          </div>
        )}
      </div>
    </>
  );
}
