import { useEffect, useState } from 'react';
import { api, ApiError } from '../api';
import { rupees } from '../format';
import type { HraResponse } from '../types';

interface Props {
  sessionId: string | null;
  defaultRent: string;
  defaultMetro: boolean | null;
}

/** Shows the three amounts the HRA exemption is based on, and which one wins. */
export default function HraCard({ sessionId, defaultRent, defaultMetro }: Props) {
  const [basic, setBasic] = useState('');
  const [hra, setHra] = useState('');
  const [rent, setRent] = useState('');
  const [metro, setMetro] = useState<boolean | null>(null);
  const [result, setResult] = useState<HraResponse | null>(null);
  const [error, setError] = useState('');

  useEffect(() => { if (!rent && defaultRent) setRent(defaultRent); }, [defaultRent]); // eslint-disable-line
  useEffect(() => { if (metro === null && defaultMetro !== null) setMetro(defaultMetro); }, [defaultMetro]); // eslint-disable-line

  async function calculate() {
    setError('');
    if (metro === null) { setError('Choose metro or non-metro'); return; }
    if ([basic, hra, rent].some((v) => v === '' || Number(v) < 0)) {
      setError('Enter basic salary, HRA and rent as monthly amounts (zero or more)');
      return;
    }
    try {
      setResult(await api.hra({
        sessionId, basicMonthly: Number(basic), hraMonthly: Number(hra), rentMonthly: Number(rent), metro,
      }));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Could not calculate. Please try again.');
    }
  }

  const row = (key: HraResponse['limitingFactor'], label: string, value: number) => (
    <div className={`hra-row${result?.limitingFactor === key ? ' win' : ''}`}>
      <span>{label}{result?.limitingFactor === key ? '  ← smallest, this is your exemption' : ''}</span>
      <span>{rupees(value)}/yr</span>
    </div>
  );

  return (
    <div className="card" id="hra">
      <div className="card-head">
        <span className="icon-tile" aria-hidden="true">🧮</span>
        <div>
          <h2>How much does HRA save you?</h2>
          <p className="sub">Enter monthly amounts from your salary slip. The exemption is the smallest of three amounts.</p>
        </div>
      </div>
      <div className="grid">
        <label className="field">Basic salary (₹/month)
          <input type="number" min="0" value={basic} onChange={(e) => setBasic(e.target.value)} />
        </label>
        <label className="field">HRA received (₹/month)
          <input type="number" min="0" value={hra} onChange={(e) => setHra(e.target.value)} />
        </label>
        <label className="field">Rent paid (₹/month)
          <input type="number" min="0" value={rent} onChange={(e) => setRent(e.target.value)} />
        </label>
        <div className="field">
          City type
          <div className="tiles compact">
            {[true, false].map((m) => (
              <label key={String(m)} className={`tile${metro === m ? ' on' : ''}`}>
                <input type="radio" name="metro" checked={metro === m} onChange={() => setMetro(m)} />
                <span className="t-title">{m ? 'Metro · 50%' : 'Non-metro · 40%'}</span>
              </label>
            ))}
          </div>
          <small>From April 2026, Bengaluru, Hyderabad, Pune and Ahmedabad count as metro too.</small>
        </div>
      </div>
      <div className="actions">
        <button type="button" onClick={calculate}>Calculate HRA exemption</button>
        {error && <span className="err">{error}</span>}
      </div>

      {result && (
        <>
          <div className="hra-rows">
            {row('HRA_RECEIVED', 'HRA received', result.hraReceived)}
            {row('RENT_MINUS_10_PCT_BASIC', 'Rent paid minus 10% of basic', result.rentMinus10PctBasic)}
            {row('PCT_OF_BASIC', `${result.pctUsed}% of basic salary`, result.pctOfBasic)}
          </div>
          <div className="hra-total">
            <span>Your HRA exemption</span>
            <span className="big">{rupees(result.exemption)}/yr</span>
            {result.taxableHra > 0 && <span className="sub">· taxable HRA {rupees(result.taxableHra)}/yr</span>}
          </div>
          <div className="notice info">{result.note}</div>
        </>
      )}
    </div>
  );
}
