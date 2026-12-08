import { useState } from 'react';
import { addMonths, dayOf, monthLabel } from '../format';
import type { PaymentRow, RentForm } from '../types';

interface Props {
  form: RentForm;
  rows: PaymentRow[];
  setRows: (rows: PaymentRow[]) => void;
  errorFor: (field: string) => string | undefined;
}

/**
 * One row per receipt. Reference is optional: if left blank, the receipt prints an empty line
 * so the user can write the UTR or cheque number by pen after printing.
 */
export default function PaymentSection({ form, rows, setRows, errorFor }: Props) {
  const [sameDay, setSameDay] = useState('');
  const online = form.paymentMode !== 'CASH';
  const refLabel = form.paymentMode === 'CHEQUE' ? 'Cheque no.' : 'UTR / reference no.';
  const step = form.frequency === 'QUARTERLY' ? 3 : 1;

  if (rows.length === 0) return null;

  const update = (i: number, patch: Partial<PaymentRow>) =>
    setRows(rows.map((r, j) => (j === i ? { ...r, ...patch } : r)));

  const applySameDay = () => {
    const d = Number(sameDay);
    if (!d || d < 1 || d > 31) return;
    setRows(rows.map((r) => ({ ...r, paidOn: dayOf(r.periodStart, d) })));
  };

  const periodText = (start: string) => {
    if (step === 1) return monthLabel(start);
    let end = addMonths(start, 2);
    if (form.endMonth && end > form.endMonth) end = form.endMonth;
    return end === start ? monthLabel(start) : `${monthLabel(start)} – ${monthLabel(end)}`;
  };

  return (
    <div className="card">
      <div className="card-head">
        <span className="icon-tile" aria-hidden="true">💳</span>
        <div>
          <h2>Payment details <span style={{ color: 'var(--faint)', fontWeight: 400 }}>(optional)</span></h2>
          <p className="sub">
        {online
          ? `Add the date and ${form.paymentMode === 'CHEQUE' ? 'cheque number' : 'UTR'} if you have them. Leave a box empty and the receipt will have a blank line you can fill in by pen.`
          : 'Add the date you paid each time. For cash, your landlord must sign every receipt.'}
          </p>
        </div>
      </div>
      <div className="actions" style={{ marginTop: 0, marginBottom: 14 }}>
        <label className="field" style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
          Paid on day
          <input type="number" min="1" max="31" style={{ width: 80 }} value={sameDay}
                 onChange={(e) => setSameDay(e.target.value)} />
          of every month
        </label>
        <button type="button" className="secondary" onClick={applySameDay}>Fill all dates</button>
      </div>
      <table>
        <thead>
          <tr>
            <th>Period</th>
            <th>Paid on</th>
            {online && <th>{refLabel}</th>}
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => {
            const error = errorFor(`payments[${r.periodStart}]`);
            return (
              <tr key={r.periodStart}>
                <td>{periodText(r.periodStart)}</td>
                <td><input type="date" value={r.paidOn} onChange={(e) => update(i, { paidOn: e.target.value })} /></td>
                {online && (
                  <td>
                    <input value={r.reference} className={error ? 'invalid' : ''}
                           placeholder="leave blank to write by pen"
                           onChange={(e) => update(i, { reference: e.target.value.toUpperCase() })} />
                    {error && <span className="err">{error}</span>}
                  </td>
                )}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
