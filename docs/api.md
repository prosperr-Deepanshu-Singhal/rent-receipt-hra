# REST API

Base path: same origin as the app (nginx forwards `/api` and `/admin/api` to the backend). Errors return JSON with a code and message; validation errors list each field.

## Public

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/sessions` | Start an anonymous session → `{ "sessionId": "…" }` |
| GET | `/api/config/rules` | Thresholds, metro list, whether AI is on |
| GET | `/api/config/metro?city=Bengaluru&date=YYYY-MM-DD` | Is the city a metro in that financial year |
| POST | `/api/receipts/validate` | Check rent details while typing (nothing saved) |
| POST | `/api/sessions/{id}/rent` | Save rent details, create receipts |
| POST | `/api/hra/calculate` | HRA exemption (saved against the session) |
| POST | `/api/leads` | Name, contact, consent → scored lead |
| GET | `/api/receipts/{sessionId}/pdf` | Receipts PDF; 403 until a lead exists |
| GET | `/api/verify/{receiptNo}` | Verify page data (masked) |
| POST | `/api/extract` | Multipart `file`; AI fills the form; 503 when AI is off |

### Example: save rent

```http
POST /api/sessions/6f1c…/rent
Content-Type: application/json

{
  "tenantName": "Riya Sharma",
  "landlordName": "Prakash Kumar",
  "landlordAddress": "12, 4th Cross, Indiranagar, Bengaluru",
  "monthlyRent": 25000,
  "startMonth": "2026-04",
  "endMonth": "2027-03",
  "city": "Bengaluru",
  "landlordPan": "ABCPK1234F",
  "paymentMode": "UPI",
  "frequency": "MONTHLY",
  "hasAgreement": false,
  "payments": [{ "periodStart": "2026-04", "paidOn": "2026-04-03", "reference": "412345678901" }]
}
```

Response: `rentDetailsId`, a list of receipts (`receiptNo`, `period`, `amount`, `stampRequired`), and warnings.

### Example: HRA

```http
POST /api/hra/calculate
{ "sessionId": "6f1c…", "basicMonthly": 60000, "hraMonthly": 24000, "rentMonthly": 25000, "metro": false }
```

Response: `hraReceived`, `rentMinus10PctBasic`, `pctOfBasic`, `pctUsed`, `exemption`, `limitingFactor`, `taxableHra`, `note` (yearly amounts).

### Example: lead

```http
POST /api/leads
{ "sessionId": "6f1c…", "name": "Riya", "phone": "9876543210", "email": "riya@example.com", "consent": true, "declaration": true }
```

Response: `{ "leadId": "…", "canDownload": true }`.

## Admin (HTTP Basic)

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/admin/api/me` | Check login |
| GET | `/admin/api/leads` | Leads sorted by score, masked contact, reasons |
| GET | `/admin/api/leads/export.csv` | CSV (formula-safe) |
| GET | `/admin/api/funnel` | Counts per funnel step |
| GET | `/admin/api/rules` | Current rule values |

## Status codes

| Code | When |
| --- | --- |
| 400 | Validation failed |
| 401 | Admin login missing or wrong |
| 403 | PDF requested before lead capture |
| 404 | Unknown session or receipt |
| 413 | Upload too large |
| 422 | AI could not read the agreement |
| 502 / 504 | AI provider error / timeout |
| 503 | AI switched off |
