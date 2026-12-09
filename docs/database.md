# Database

PostgreSQL 16. Schema is created **only** by Flyway (`backend/src/main/resources/db/migration`); Hibernate runs in `validate` mode and never changes tables.

Diagram: [diagrams/er-diagram.excalidraw](diagrams/er-diagram.excalidraw)

```mermaid
erDiagram
  USER_SESSION ||--o{ RENT_DETAILS : has
  RENT_DETAILS ||--o{ RECEIPT : generates
  USER_SESSION ||--o{ HRA_CALCULATION : has
  USER_SESSION ||--o| LEAD : becomes
  LEAD ||--o{ LEAD_REASON : explained_by
  USER_SESSION ||--o{ FUNNEL_EVENT : records
```

## Tables

| Table | Purpose | Key constraints |
| --- | --- | --- |
| `user_session` | Anonymous visit | PK `id` (UUID) |
| `rent_details` | What the user typed; `active` = latest | `monthly_rent > 0`, `end_month >= start_month`; PAN encrypted |
| `receipt` | One row per printed receipt | `receipt_no` UNIQUE; status `VALID`/`REPLACED`; `content_hash` SHA-256; UTR/cheque encrypted |
| `hra_calculation` | HRA inputs, three amounts, exemption, limiting factor | FK session |
| `lead` | Contact + score | `session_id` UNIQUE (one lead per session); `consent` must be true; phone or email required; phone encrypted; index on `score DESC` |
| `lead_reason` | Why the score: rule code, text, points | FK lead |
| `funnel_event` | Visit → form → HRA → lead → download | FK session |
| `tax_rule_config` | Every threshold, %, weight, pattern, with `effective_from` and source URL | PK `rule_key` |
| `metro_city` | Metro list per financial year | PK city + `effective_from` |
| `admin_user` | Leads page login | `username` UNIQUE; BCrypt hash |

## Migrations

| File | Content |
| --- | --- |
| `V1__schema.sql` | All tables, constraints, indexes |
| `V2__seed_rules.sql` | Rule values and metro cities with sources |

**Never edit an applied migration.** Add `V3__something.sql` instead; Flyway runs it once on the next start.

## Data handling

- Encrypted columns (`*_enc`): AES-256-GCM. Losing `APP_ENCRYPTION_KEY` makes them unreadable, so back it up with the database.
- Local data lives in the Docker volume `pgdata` (`docker compose down -v` deletes it).
- If hosted on Render free tier: the free Postgres expires 30 days after creation, so export first if the data matters.
