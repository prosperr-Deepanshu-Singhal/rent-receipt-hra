-- Rent Receipt & HRA Helper schema

CREATE TABLE user_session (
    id          UUID PRIMARY KEY,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE rent_details (
    id                      UUID PRIMARY KEY,
    session_id              UUID NOT NULL REFERENCES user_session(id),
    tenant_name             VARCHAR(120) NOT NULL,
    landlord_name           VARCHAR(120) NOT NULL,
    landlord_address        VARCHAR(400) NOT NULL,
    monthly_rent            NUMERIC(12,2) NOT NULL CHECK (monthly_rent > 0),
    start_month             DATE NOT NULL,
    end_month               DATE NOT NULL,
    city                    VARCHAR(80) NOT NULL,
    landlord_pan_enc        BYTEA,
    landlord_no_pan_form60  BOOLEAN NOT NULL DEFAULT FALSE,
    landlord_relationship   VARCHAR(20) NOT NULL DEFAULT 'NONE',
    payment_mode            VARCHAR(10) NOT NULL,
    receipt_frequency       VARCHAR(10) NOT NULL,
    has_agreement           BOOLEAN NOT NULL,
    ai_extracted            BOOLEAN NOT NULL DEFAULT FALSE,
    agreement_rent          NUMERIC(12,2),
    declaration_accepted    BOOLEAN NOT NULL DEFAULT FALSE,
    active                  BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (end_month >= start_month)
);
CREATE INDEX idx_rent_details_session ON rent_details(session_id);

CREATE TABLE receipt (
    id                UUID PRIMARY KEY,
    rent_details_id   UUID NOT NULL REFERENCES rent_details(id),
    receipt_no        VARCHAR(24) NOT NULL UNIQUE,
    period_start      DATE NOT NULL,
    period_end        DATE NOT NULL,
    amount            NUMERIC(12,2) NOT NULL,
    payment_mode      VARCHAR(10) NOT NULL,
    paid_on           DATE,
    payment_ref_enc   BYTEA,          -- UTR or cheque no.; null = printed blank for the user to fill by pen
    stamp_required    BOOLEAN NOT NULL,
    amount_source     VARCHAR(20) NOT NULL, -- TENANT_ENTERED or AGREEMENT_MATCHED
    status            VARCHAR(10) NOT NULL DEFAULT 'VALID', -- VALID or REPLACED
    content_hash      VARCHAR(64) NOT NULL,
    generated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_receipt_rent ON receipt(rent_details_id);

CREATE TABLE hra_calculation (
    id                 UUID PRIMARY KEY,
    session_id         UUID NOT NULL REFERENCES user_session(id),
    basic_monthly      NUMERIC(12,2) NOT NULL,
    hra_monthly        NUMERIC(12,2) NOT NULL,
    rent_monthly       NUMERIC(12,2) NOT NULL,
    is_metro           BOOLEAN NOT NULL,
    hra_received       NUMERIC(12,2) NOT NULL,
    rent_minus_10pct   NUMERIC(12,2) NOT NULL,
    pct_of_basic       NUMERIC(12,2) NOT NULL,
    exemption          NUMERIC(12,2) NOT NULL,
    limiting_factor    VARCHAR(30) NOT NULL,
    rule_version       VARCHAR(40) NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_hra_session ON hra_calculation(session_id);

CREATE TABLE lead (
    id           UUID PRIMARY KEY,
    session_id   UUID NOT NULL UNIQUE REFERENCES user_session(id),
    name         VARCHAR(120) NOT NULL,
    phone_enc    BYTEA,
    email        VARCHAR(200),
    consent      BOOLEAN NOT NULL CHECK (consent),
    consent_at   TIMESTAMPTZ NOT NULL,
    score        INT NOT NULL,
    lead_types   VARCHAR(200) NOT NULL DEFAULT '',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (phone_enc IS NOT NULL OR email IS NOT NULL)
);
CREATE INDEX idx_lead_score ON lead(score DESC);

CREATE TABLE lead_reason (
    id           UUID PRIMARY KEY,
    lead_id      UUID NOT NULL REFERENCES lead(id) ON DELETE CASCADE,
    rule_code    VARCHAR(40) NOT NULL,
    reason_text  VARCHAR(200) NOT NULL,
    points       INT NOT NULL
);
CREATE INDEX idx_lead_reason_lead ON lead_reason(lead_id);

CREATE TABLE funnel_event (
    id          UUID PRIMARY KEY,
    session_id  UUID REFERENCES user_session(id),
    event_type  VARCHAR(30) NOT NULL,   -- VISIT, RECEIPTS_PREVIEWED, LEAD_CREATED, PDF_DOWNLOADED
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE tax_rule_config (
    rule_key        VARCHAR(60) PRIMARY KEY,
    rule_value      VARCHAR(200) NOT NULL,
    effective_from  DATE NOT NULL,
    effective_to    DATE,
    source_url      VARCHAR(400),
    note            VARCHAR(400)
);

CREATE TABLE metro_city (
    city            VARCHAR(80) NOT NULL,
    effective_from  DATE NOT NULL,
    source_url      VARCHAR(400),
    PRIMARY KEY (city, effective_from)
);

CREATE TABLE admin_user (
    id             UUID PRIMARY KEY,
    username       VARCHAR(60) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL
);
