# Sequence diagrams

One diagram per flow. GitHub renders these Mermaid blocks as pictures.

Participants used below:

| Name | What it is |
| --- | --- |
| User | Person in the browser |
| React | Frontend app (runs in the browser) |
| nginx | Frontend container, forwards `/api` to the backend |
| API | Spring Boot controller (`PublicController` / `AdminController`) |
| Service | Service layer class named in the step |
| Core | Pure-Java business rules (`core` package) |
| DB | PostgreSQL |
| LLM | Ollama container running Qwen3.5-4B (or Gemini) |

---

## 1. App start (backend)

```mermaid
sequenceDiagram
  participant Docker
  participant API as Spring Boot
  participant DB as PostgreSQL
  Docker->>DB: start db container
  Docker->>API: start backend container
  API->>DB: Flyway runs V1 schema and V2 rule seeds (only once)
  API->>DB: Hibernate validates tables match entities
  API->>DB: AdminBootstrap - create admin user if none exists (BCrypt hash)
  API-->>Docker: ready on port 8080
```

## 2. Open the app (session + config)

```mermaid
sequenceDiagram
  actor User
  participant React
  participant nginx
  participant API
  participant Service as SessionService / RuleService
  participant DB
  User->>React: open http://localhost:3000
  React->>nginx: GET / (static files)
  nginx-->>React: index.html, JS, CSS
  React->>nginx: POST /api/sessions
  nginx->>API: forward
  API->>Service: create session
  Service->>DB: insert user_session, funnel_event VISIT
  API-->>React: sessionId
  React->>API: GET /api/config/rules (via nginx)
  API->>Service: load thresholds and metro cities
  Service->>DB: read tax_rule_config, metro_city
  API-->>React: thresholds, metro list, AI on or off
  React-->>User: form shown (upload box only if AI is on)
```

## 3. Upload agreement (AI extraction)

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as ExtractionService
  participant LLM as Ollama (Qwen)
  User->>React: choose agreement PDF or photo
  React->>API: POST /api/extract (multipart file)
  API->>Service: extract(bytes)
  alt AI switched off
    Service-->>API: 503 EXTRACTION_UNAVAILABLE
    API-->>React: error, user fills form by hand
  else PDF with text
    Service->>Service: PDFBox reads text
    Service->>LLM: text model - return fields as JSON
  else scanned PDF or photo
    Service->>Service: render first page as image
    Service->>LLM: vision model - return fields as JSON
  end
  LLM-->>Service: answer (may contain think block)
  Service->>Service: remove think block, parse JSON, wipe file bytes
  alt answer usable
    API-->>React: tenant, landlord, address, rent, dates
    React-->>User: form pre-filled, user checks and edits
  else empty or invalid answer
    API-->>React: 422 EXTRACTION_FAILED
  else model too slow
    API-->>React: 504 timeout
  end
```

## 4. Live validation while typing

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as ReceiptService
  participant Core as RentValidator / ReceiptPlanner
  participant DB
  User->>React: types rent, dates, PAN, payment mode
  React->>API: POST /api/receipts/validate (after a short pause)
  API->>Service: validate(request)
  Service->>DB: load rules for the start date
  Service->>Core: check PAN rule, formats, month range, agreement rent
  Core-->>Service: errors, warnings, receipt preview
  API-->>React: ok or errors, panRequired, preview
  React-->>User: messages next to fields (nothing saved)
```

## 5. Save rent details and create receipts

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as ReceiptService
  participant Core
  participant DB
  User->>React: Get my receipts
  React->>API: POST /api/sessions/{id}/rent
  API->>Service: save(sessionId, request) in one transaction
  Service->>Core: RentValidator
  alt errors
    API-->>React: 400 with field errors
  else valid
    Service->>DB: mark old rent_details inactive, old receipts REPLACED
    Service->>Core: ReceiptPlanner - split into months or quarters, stamp flag
    Service->>Core: ReceiptHash - SHA-256 of printed fields
    Service->>DB: insert rent_details and receipts (PAN, UTR encrypted), funnel_event RECEIPTS_PREVIEWED
    API-->>React: receipt numbers, periods, amounts, warnings
  end
```

## 6. HRA calculation

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as HraService
  participant Core as HraCalculator
  participant DB
  User->>React: basic, HRA, rent, metro
  React->>API: POST /api/hra/calculate
  API->>Service: calculate
  Service->>DB: load HRA percentages
  Service->>Core: HRA received, rent minus 10 percent basic, 50 or 40 percent basic
  Core-->>Service: smallest amount = exemption, limiting factor
  Service->>DB: insert hra_calculation
  API-->>React: yearly amounts, exemption, taxable HRA, old-regime note
```

## 7. Lead capture and scoring

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as LeadService
  participant Core as LeadScorer
  participant DB
  User->>React: name, phone or email, consent, declaration
  React->>API: POST /api/leads
  API->>Service: capture
  alt no consent or no contact
    API-->>React: 400
  else ok
    Service->>DB: load rent details, HRA result, scoring weights
    Service->>Core: score - no agreement, high HRA, high rent, cash, both contacts
    Core-->>Service: score, reasons, lead types
    Service->>DB: insert lead (phone encrypted), lead_reason rows, funnel_event LEAD_CREATED
    API-->>React: leadId, canDownload true
  end
```

## 8. Download the receipts PDF

```mermaid
sequenceDiagram
  actor User
  participant React
  participant API
  participant Service as PdfService
  participant DB
  React->>API: GET /api/receipts/{sessionId}/pdf
  API->>DB: lead exists for this session?
  alt no lead
    API-->>React: 403 LEAD_REQUIRED
  else lead exists
    API->>DB: load active rent details and VALID receipts
    API->>Service: build PDF
    Service->>Service: 2 receipts per A4 page, cut line
    Service->>Service: QR code to /verify/{receiptNo}
    Service->>Service: UTR or blank pen line, signature line, stamp box if needed
    Service->>Service: Prosperr.io watermark (WATERMARK_TEXT)
    API->>DB: funnel_event PDF_DOWNLOADED
    API-->>React: application/pdf
    React-->>User: file saved
  end
```

## 9. HR verifies a receipt (QR)

```mermaid
sequenceDiagram
  actor HR
  participant React as Verify page
  participant API
  participant Service as VerifyService
  participant DB
  HR->>React: scan QR, opens /verify/{receiptNo}
  React->>API: GET /api/verify/{receiptNo}
  API->>Service: verify
  Service->>DB: find receipt and its rent details
  alt not found
    API-->>React: 404
  else found
    Service->>Service: recompute hash, compare with content_hash
    Service->>Service: mask names, PAN, UTR
    API-->>React: status VALID or REPLACED, integrity ok, masked details
    React-->>HR: shows whether this receipt is current and unchanged
  end
```

## 10. Admin: login, leads, CSV

```mermaid
sequenceDiagram
  actor Admin
  participant React as Admin page
  participant Sec as Spring Security
  participant API as AdminController
  participant Service as AdminLeadService
  participant DB
  Admin->>React: open /admin, enter username and password
  React->>Sec: GET /admin/api/me (HTTP Basic header)
  Sec->>DB: load admin_user, check BCrypt hash
  alt wrong password
    Sec-->>React: 401
  else correct
    Sec->>API: allowed
    API-->>React: ok
    React->>API: GET /admin/api/leads and /admin/api/funnel
    API->>Service: leads sorted by score, funnel counts
    Service->>DB: read lead, lead_reason, funnel_event
    API-->>React: masked phone, reasons, score
    Admin->>React: Export CSV
    React->>API: GET /admin/api/leads/export.csv
    API-->>React: CSV (masked, formula-safe)
  end
```
