# System design

## 1. Problem

Every January to March, salaried employees who pay rent must give their employer rent receipts to claim HRA. Most make receipts on random sites and get them wrong (missing landlord PAN, wrong months, amounts that don't match the agreement), so HR rejects them. Many don't know how much HRA saves them, or that HRA counts only under the old tax regime.

These people are Prosperr's customers (rental agreements, tax planning), but there is no free, useful way to reach them at that moment, and sales gets leads with no context.

## 2. Goals

| Goal | Measure |
| --- | --- |
| **Customer acquisition data** (main goal) | Consented leads with a score and readable reasons |
| Correct, HR-ready receipts | PAN rule, payment proof, stamp rule enforced; QR verify page |
| Show the HRA saving | Three amounts and the exemption, step by step |
| Work without AI | Manual form always works; AI only pre-fills |
| Privacy | PAN/phone/UTR encrypted, masked, never logged; uploads never stored |

Out of scope for v1: old vs new regime comparison, email/WhatsApp delivery, landlord e-sign, agreement checkout.

## 3. Architecture

Diagram: [diagrams/architecture.excalidraw](diagrams/architecture.excalidraw)

```mermaid
flowchart TB
  B[Browser: React app] -->|HTTPS| N[frontend: nginx<br/>serves React, forwards /api]
  N -->|/api, /admin/api| S[backend: Spring Boot]
  S --> P[(PostgreSQL)]
  S -. optional .-> O[ollama: local LLM]
  S -. optional .-> G[Gemini API]
```

| Component | Technology | Responsibility |
| --- | --- | --- |
| Frontend | React 18 + Vite + TypeScript, served by nginx | UI; nginx is a reverse proxy, so the browser sees one origin (no CORS) |
| Backend | Spring Boot 3.5, Java 21 | REST API, validation, tax rules, PDF + QR, lead scoring, security, encryption |
| Database | PostgreSQL 16, Flyway | Sessions, rent details, receipts, HRA results, leads, rule values |
| AI (optional) | Ollama (Qwen3.5-4B) locally, or Gemini | Reads an uploaded agreement and returns form fields as JSON |

## 4. Key design decisions

| Decision | Why | Trade-off |
| --- | --- | --- |
| Monorepo: `backend/`, `frontend/`, `docs/` | One place for code, docs and releases | Larger repo |
| REST, not GraphQL | File upload and PDF download are binary; small data model | — |
| nginx reverse proxy | Same origin for browser, so no CORS; serves static files | One more container |
| Business rules in a pure-Java `core` package | Unit-testable without Spring or a database | Copying between DTO, core input and entity |
| Tax rules in a database table with dates and sources | Income-tax Act 2025 / Rules 2026 changed values; no release needed to change a rule; old years still compute correctly | Rules must be seeded/migrated |
| Anonymous session, lead only at download | User sees value before giving contact details | Some users leave before the lead step (tracked in the funnel) |
| AI behind one service using the OpenAI-compatible format | Provider is configuration: Hugging Face, Gemini or a local model | Lowest common denominator of provider features |
| AI is optional | Brief requires everything to work without it; providers can be busy | Manual entry when AI is off |
| Receipt hash + QR verify page | HR can see a receipt wasn't edited after generation | Doesn't prove rent was paid (signature and bank records do) |
| Field-level AES-256-GCM encryption | PAN, phone and UTR unreadable even with DB access | Can't search those columns |

## 5. Main flows

- **User flow:** [diagrams/user-flow.excalidraw](diagrams/user-flow.excalidraw)
- **"Get my receipts" sequence:** [diagrams/request-sequence.excalidraw](diagrams/request-sequence.excalidraw)

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as Spring Boot API
  participant D as PostgreSQL
  B->>A: POST /api/sessions/{id}/rent
  A->>D: validate, mark old receipts REPLACED, save receipts + hash
  A-->>B: receipt numbers
  B->>A: POST /api/leads (consent)
  A->>D: score from rent + HRA, save lead + reasons
  A-->>B: lead id
  B->>A: GET /api/receipts/{id}/pdf
  A->>D: lead exists? load receipts
  A-->>B: PDF (watermark, QR, stamp box)
```

## 6. Security and privacy

- Admin API (`/admin/api/**`) behind Spring Security, HTTP Basic, BCrypt; stateless, no cookies, so CSRF is off.
- PAN, phone, UTR encrypted at rest (AES-256-GCM, random IV), masked on every screen and in CSV, masked in logs by a Logback converter.
- Uploaded agreements processed in memory and wiped; never stored.
- Consent and a "details are true" declaration required before download.
- CSV export neutralises spreadsheet formulas.

## 7. Scaling and reliability

- Backend is stateless: run more copies behind a load balancer for the January–March peak.
- Database work per request is small (a few inserts and lookups by indexed keys).
- AI is the slow part (seconds to a minute); it can be switched off under load or moved to a paid provider.
- Hosting (planned): Render free tier for the demo; production would use paid instances and a managed database.

## 8. Known limits

| Limit | Planned fix |
| --- | --- |
| App can't prove the typed rent is true | Landlord OTP or e-sign confirmation |
| UTR checks are format-only | Bank/UPI verification partner |
| Free AI tiers can be busy (503) | Retry + fallback model, or paid tier |
| Local LLM is slow on CPU | GPU server, or rules-first parsing (PDFBox/Tess4J + regex) with LLM fallback |
| Phone masked even for sales | "Reveal phone" with an audit log |
