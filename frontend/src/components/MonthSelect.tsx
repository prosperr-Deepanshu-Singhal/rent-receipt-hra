import { useEffect, useState } from 'react';

const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October',
  'November', 'December'];

interface Props {
  value: string; // "YYYY-MM" or ""
  onChange: (value: string) => void;
  invalid?: boolean;
}

/** Month + year dropdowns. Works in every browser (Safari has no native month picker). */
export default function MonthSelect({ value, onChange, invalid }: Props) {
  const thisYear = new Date().getFullYear();
  const years = [thisYear - 2, thisYear - 1, thisYear, thisYear + 1, thisYear + 2];
  const [month, setMonth] = useState(value ? value.slice(5, 7) : '');
  const [year, setYear] = useState(value ? value.slice(0, 4) : '');

  // Follow outside changes (e.g. AI filled the start month).
  useEffect(() => {
    if (value) { setMonth(value.slice(5, 7)); setYear(value.slice(0, 4)); }
  }, [value]);

  const update = (m: string, y: string) => {
    setMonth(m);
    setYear(y);
    onChange(m && y ? `${y}-${m}` : '');
  };

  return (
    <div className="month-pair">
      <select className={invalid ? 'invalid' : ''} value={month} onChange={(e) => update(e.target.value, year)} aria-label="Month">
        <option value="">Month</option>
        {MONTHS.map((name, i) => <option key={name} value={String(i + 1).padStart(2, '0')}>{name}</option>)}
      </select>
      <select className={invalid ? 'invalid' : ''} value={year} onChange={(e) => update(month, e.target.value)} aria-label="Year">
        <option value="">Year</option>
        {years.map((y) => <option key={y} value={String(y)}>{y}</option>)}
      </select>
    </div>
  );
}
