# Rent Receipt & HRA Helper

A free web app for salaried renters: correct rent receipts as one PDF, the HRA exemption worked out step by step, and every downloader saved as a scored lead for sales.

Stack: **React + Vite + TypeScript**, **Spring Boot 3 (Java 21)**, **PostgreSQL 16**, **Ollama** running a local **Qwen3.5-4B** model (agreement extraction only, optional). Gemini can be used instead by changing `.env`.

## Documentation

| | |
| --- | --- |
| [System design](docs/system-design.md) | Goals, architecture, decisions, trade-offs |
| [Low-level design](docs/lld.md) | Packages, classes, request lifecycle, security |
| [Sequence diagrams](docs/sequence-diagrams.md) | Every flow, step by step |
| [Full flowchart](docs/flowchart.md) | All paths, including errors and optional steps |
| [Database](docs/database.md) | Tables, relations, migrations |
| [API](docs/api.md) | Endpoints with examples |
| [Excalidraw diagrams](docs/README.md#diagrams-excalidraw) | Architecture, layers, user flow, ER (open at excalidraw.com) |

## Run it

### Option A: everything in Docker (easiest)

```bash
cp .env.example .env                                  # local AI settings are already filled in
docker compose --profile local-ai up -d --build       # 4 containers: db, backend, frontend, ollama
docker compose exec ollama ollama pull qwen3.5:4b     # first time only: downloads the model (~3 GB)
```

- App: http://localhost:3000
- Leads page: http://localhost:3000/admin (default login `admin` / `admin123`, or what you set in `.env`)
- API: http://localhost:8080

Needs Docker Compose 2.24 or newer (for the optional `.env` file).

### Option B: run each part yourself (for development)

```bash
# 1. Database
docker compose up -d db

# 2. Backend (http://localhost:8080)
cd backend
mvn spring-boot:run
# with local AI:  docker compose --profile local-ai up -d ollama
#   then: HF_API_KEY=local HF_BASE_URL=http://localhost:11434/v1 HF_TEXT_MODEL=qwen3.5:4b HF_VISION_MODEL=qwen3.5:4b mvn spring-boot:run

# 3. Frontend (http://localhost:5173, proxies /api to :8080)
cd frontend
npm install
npm run dev
```

Run the unit tests with `cd backend && mvn test`.

## Demo script (the brief's checks)

1. **PAN prompt.** City Bengaluru, rent ₹25,000, April 2026 to March 2027, no PAN. The app asks for the landlord's PAN because rent for the period is ₹3 lakh. Add `ABCPK1234F`, fill in the contact box, download 12 receipts.
2. **AI fill.** With the local AI running (Option A), upload `sample-data/sample-rental-agreement.pdf`. The form fills itself (the local model takes about 30–90 seconds on a laptop). Change one field (e.g. the tenant name) and download: the receipts show the change.
3. **AI off.** Set `HF_API_KEY=` (empty) in `.env` and run `docker compose --profile local-ai up -d backend`. The upload box says automatic reading is unavailable; the manual form works end to end.
4. **HRA.** Basic ₹60,000, HRA ₹24,000, rent ₹25,000, non-metro → ₹2,88,000 received, ₹2,28,000 rent minus 10% of basic, ₹2,88,000 as 40% of basic → exemption **₹2,28,000/yr**.
5. **Leads page.** Use the same browser tab for steps 1 and 4 (same session), leave "I have a rental agreement" unticked. The lead shows reasons "No rental agreement" and "HRA exemption ₹2.28L/yr" (score 55).
6. **Restart.** `docker compose restart backend` (or stop and start everything). Leads are still there, because data lives in the `pgdata` volume. Logs show no PAN or phone numbers (`docker compose logs backend`).

Bonus: scan the QR on any receipt (or open `/verify/<receipt no>`) to see the verify page HR would see.

## How it works

```
React app ──REST──> Spring Boot API ──> PostgreSQL
                         └──(optional)──> Ollama: local Qwen3.5-4B (extraction only)
```

| Endpoint | Purpose |
| --- | --- |
| `POST /api/sessions` | Start an anonymous session |
| `GET /api/config/rules`, `GET /api/config/metro` | Thresholds, metro list, whether AI is on |
| `POST /api/receipts/validate` | Check rent details while typing (nothing saved) |
| `POST /api/sessions/{id}/rent` | Save rent details and create receipts |
| `POST /api/hra/calculate` | HRA exemption (saved against the session) |
| `POST /api/leads` | Name, contact, consent; scores the lead |
| `GET /api/receipts/{sessionId}/pdf` | Receipts PDF, only after the lead exists |
| `GET /api/verify/{receiptNo}` | Public verify page data (masked) |
| `POST /api/extract` | Upload agreement, AI extracts fields (503 when AI is off) |
| `GET /admin/api/leads`, `/leads/export.csv`, `/funnel` | Leads page (admin login) |

Code layout (backend):

- `core/` business rules in plain Java, no Spring: HRA formula, validation, receipt splitting, lead scoring, masking, amounts in words. Fully unit-tested (`CoreLogicTest`).
- `service/` rules from the DB, receipts, PDF + QR, extraction, leads, verify.
- `domain/` + `repo/` JPA entities and repositories. Schema comes only from Flyway (`db/migration`).
- `web/` controllers, request/response records, error handling.

### Tax rules live in the database

`tax_rule_config` and `metro_city` hold every threshold, percentage, scoring weight and format pattern, each with a source URL (`V2__seed_rules.sql`). Change a value there; no code change needed. Metro status depends on the financial year, so Bengaluru is non-metro for FY 2025-26 and metro from FY 2026-27.

### Receipts

- One per month or per quarter, two per A4 page, with a cut line.
- Online payments: the UTR or cheque number is printed if the user typed it; otherwise the receipt has a blank line to fill in by pen. Landlord signature is optional.
- Cash: landlord signature required; a "₹1 revenue stamp" box is printed when the receipt is above ₹5,000. The app never draws a signature or a stamp.
- Each receipt has a random receipt number and a QR code to `/verify/<no>`. A SHA-256 hash of the printed fields is stored, so the verify page can show whether the record is unchanged. If the user saves new details, old receipts show as "replaced".

### Lead scoring

| Rule | Points | Lead type |
| --- | --- | --- |
| No rental agreement | 30 | Rental agreement |
| HRA exemption ≥ ₹1.5L/yr | 25 | Tax planning |
| Rent > ₹50,000/month | 35 | High value (TDS on rent) |
| Cash payment and no agreement | 15 | Rental agreement |
| Both phone and email | 10 | - |

Weights are example values in `tax_rule_config`; tune them with sales.

### Privacy

- Landlord PAN, phone and UTR are AES-256-GCM encrypted in the database (`APP_ENCRYPTION_KEY`).
- Masked on the leads page, CSV and verify page (`ABCPK****F`, `98******10`).
- Logs go through a masking converter as a safety net, and the code never logs request bodies.
- Uploaded agreements are processed in memory and wiped; nothing is stored.
- Consent and a "details are true" declaration are required before download.

## Assumptions

- HRA exemption applies only under the old tax regime (shown next to the result).
- The ₹1 lakh PAN threshold is checked on the rent for the period entered.
- A receipt run covers at most 12 months; a last quarter can be partial.
- UTR and cheque checks are format checks only (12 digits for UPI/IMPS, 16 characters for NEFT, 6 digits for cheques). No bank verification.
- The app can't verify that the rent typed is true. The QR proves a receipt wasn't altered after generation; truth comes from the landlord's signature, bank records and the agreement.
- PDFs print "Rs." instead of ₹ because the built-in PDF fonts lack the rupee sign.

## Not done yet / next steps

- Old vs new regime comparison, email/WhatsApp delivery, draft rental agreement + checkout link.
- Landlord confirmation by OTP or e-sign.
- "Reveal phone" for sales with an audit log (phone is masked everywhere today).
- Rate limiting on the public API.
