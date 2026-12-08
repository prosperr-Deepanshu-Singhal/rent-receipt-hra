import { useState } from 'react';
import { api, ApiError } from '../api';
import type { ExtractResponse } from '../types';

interface Props {
  aiEnabled: boolean;
  onExtracted: (data: ExtractResponse) => void;
}

/** Optional: AI reads the agreement and fills the form. The manual form always works without it. */
export default function UploadCard({ aiEnabled, onExtracted }: Props) {
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<{ kind: 'ok' | 'error' | 'warn'; text: string } | null>(null);

  async function onFile(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setBusy(true);
    setMsg(null);
    try {
      const data = await api.extract(file);
      onExtracted(data);
      setMsg({ kind: 'ok', text: 'We filled in what we could read. Please check every field below before continuing.' });
    } catch (err) {
      const text = err instanceof ApiError ? err.message : 'Upload failed. Please fill in the form by hand.';
      setMsg({ kind: err instanceof ApiError && err.status === 503 ? 'warn' : 'error', text });
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card" id="upload">
      <div className="card-head">
        <span className="icon-tile" aria-hidden="true">📄</span>
        <div>
          <h2>Upload your rental agreement</h2>
          <p className="sub">
            PDF or photo. AI reads the landlord, tenant, address, rent and start date, then the file is deleted.
            {!aiEnabled && ' Automatic reading is switched off right now, so please fill in the form below.'}
          </p>
        </div>
      </div>
      <input type="file" accept="application/pdf,image/jpeg,image/png" onChange={onFile} disabled={busy} />
      {busy && <div className="notice info">Reading your agreement…</div>}
      {msg && <div className={`notice ${msg.kind}`}>{msg.text}</div>}
    </div>
  );
}
