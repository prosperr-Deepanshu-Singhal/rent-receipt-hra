# Low-level design (backend)

Diagram: [diagrams/backend-layers.excalidraw](diagrams/backend-layers.excalidraw)

## 1. Packages

```
com.rentreceipt
├── web/        controllers, DTO records, ApiException, GlobalExceptionHandler
├── service/    orchestration + transactions (one service per use case)
├── core/       business rules, pure Java (no Spring, no DB)
├── domain/     JPA entities
├── repo/       Spring Data repositories
├── crypto/     FieldEncryptor (AES-256-GCM) + EncryptedStringConverter (JPA)
├── logging/    MaskingMessageConverter (Logback %maskedMsg)
└── config/     AppProperties, SecurityConfig, AdminBootstrap
```

**Rule:** each layer calls only the one below. `web` never touches repositories; `core` knows nothing about Spring or HTTP.

```mermaid
flowchart TB
  F[Spring Security filter] --> W[web: controllers]
  W --> S[service]
  S --> C[core: pure Java rules]
  S --> R[repo: Spring Data JPA]
  R --> D[(PostgreSQL)]
```

## 2. Objects per layer

| Layer | Object | Example |
| --- | --- | --- |
| web | DTO (Java `record`) | `RentRequest`, `SaveRentResponse`, `LeadRequest` |
| core | Plain input/output | `RentInput`, `RuleSet`, HRA result |
| domain | JPA entity | `RentDetails`, `Receipt`, `Lead` |

DTOs keep the API contract stable and stop entities (with encrypted fields) leaking into JSON.

## 3. Classes

### core (all unit-tested in `CoreLogicTest`)

| Class | Responsibility |
| --- | --- |
| `RuleSet` | Snapshot of rule values for a date (thresholds, %s, weights, patterns) |
| `RentValidator` | Errors/warnings: PAN needed above ₹1L for the period, PAN/UTR/cheque format, month range ≤ 12, agreement rent mismatch |
| `ReceiptPlanner` | Splits a period into monthly/quarterly receipts; stamp flag for cash > ₹5,000 |
| `HraCalculator` | Smallest of: HRA received, rent − 10% basic, 50%/40% of basic (metro by FY) |
| `LeadScorer` | Points + reasons + lead types from rent, HRA, agreement, payment mode, contact |
| `Masking` | `ABCPK****F`, `98******10` |
| `Money` | Indian formatting, lakh text, amount in words |
| `ReceiptHash` | SHA-256 over printed fields → `content_hash` |

### service

| Class | Responsibility |
| --- | --- |
| `SessionService` | Create anonymous session |
| `RuleService` | Load `tax_rule_config` + `metro_city` into a `RuleSet` |
| `ReceiptService` | Validate, mark old receipts `REPLACED`, save rent details + receipts (`@Transactional`) |
| `HraService` | Calculate and save HRA |
| `LeadService` | Require consent, score, save lead + reasons |
| `PdfService` | OpenPDF: two receipts per A4 page, QR (ZXing), stamp box, watermark (`WATERMARK_TEXT`) |
| `VerifyService` | Receipt by number, masked, integrity check (recompute hash) |
| `ExtractionService` | PDF/image → text (PDFBox) → LLM (OpenAI-compatible) → JSON → fields; strips `<think>` blocks |
| `FunnelService` | Records funnel events |
| `AdminLeadService` | Leads list, CSV (formula-safe), funnel counts |

## 4. Request lifecycle: `POST /api/sessions/{id}/rent`

1. Security filter: public path, passes.
2. Jackson → `RentRequest` record.
3. `PublicController` → `ReceiptService.save(sessionId, request)`.
4. `RuleService` builds the `RuleSet` for the start date.
5. `RentValidator` (core) → errors → `ApiException(400)` → `GlobalExceptionHandler` → JSON error.
6. Old receipts for the session → `REPLACED`; `ReceiptPlanner` makes new ones; `ReceiptHash` per receipt.
7. Repos save; `EncryptedStringConverter` encrypts PAN and UTR on the way in.
8. Transaction commits; DTO `SaveRentResponse` returned.

## 5. AI extraction

```mermaid
flowchart LR
  U[Upload PDF/image ≤ limit] --> T{PDF has text?}
  T -- yes --> TX[PDFBox text] --> L[LLM: text model]
  T -- no --> IMG[image] --> V[LLM: vision model]
  L --> P[strip think, parse JSON]
  V --> P --> R[ExtractResponse: form fields]
```

- Config only: `HF_API_KEY`, `HF_BASE_URL`, `HF_TEXT_MODEL`, `HF_VISION_MODEL`, `APP_HF_TIMEOUTSECONDS`. Works with Ollama (local), Gemini, Hugging Face.
- No key → `/api/config/rules` reports AI off; `/api/extract` returns 503; the UI hides upload.
- Bytes are never stored; the array is wiped after use.

## 6. Security

| Concern | Implementation |
| --- | --- |
| Admin auth | `SecurityConfig`: HTTP Basic on `/admin/api/**`, BCrypt, stateless, CSRF off (no cookies) |
| First admin | `AdminBootstrap` creates `ADMIN_USERNAME`/`ADMIN_PASSWORD` only if no admin exists |
| Encryption at rest | `FieldEncryptor` AES-256-GCM, random 12-byte IV per value, key `APP_ENCRYPTION_KEY` |
| Logs | `%maskedMsg` converter masks PAN/phone/UTR patterns; request bodies never logged |
| Errors | `GlobalExceptionHandler`: stable error codes, no stack traces to clients |

## 7. Configuration

All in `application.yml`, overridable by environment variables: `PORT`, `DB_URL` or `DB_HOST/DB_PORT/DB_NAME`, `DB_USER`, `DB_PASSWORD`, `APP_ENCRYPTION_KEY`, `ADMIN_*`, `PUBLIC_BASE_URL` (used in QR links), `WATERMARK_TEXT`, `HF_*`, `TOMCAT_MAX_THREADS`.

## 8. Frontend

| Part | Files |
| --- | --- |
| Pages | Home (form, upload, HRA, lead box), Verify (`/verify/:no`), Admin (`/admin`) |
| API client | `src/api.ts`: one function per endpoint, friendly messages for 413/502/503/504 |
| Styling | `styles.css` in Prosperr's look |
| Serving | nginx: static files + proxy `/api` and `/admin/api` to `BACKEND_URL` |
