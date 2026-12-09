# Full flowchart

Every path through the app, including errors and the optional AI step. GitHub renders the Mermaid block as a picture.

Colours: purple = user action, teal = server work, amber = decision, gray = outcome.

```mermaid
flowchart TD
  A(["User opens the app"]) --> B["Create session, load rules"]
  B --> C{"AI switched on?"}
  C -- no --> F["Fill the form by hand"]
  C -- yes --> D{"Upload an agreement?"}
  D -- no --> F
  D -- yes --> E["Local AI reads the agreement"]
  E --> E1{"Fields returned?"}
  E1 -- "no: error or timeout" --> F
  E1 -- yes --> E2["Form pre-filled, user checks and edits"]
  E2 --> G
  F --> G["Rent, months, landlord, city, payment mode"]

  G --> H{"Rent for the period above Rs 1 lakh?"}
  H -- yes --> H1["Landlord PAN required, or declare no PAN"]
  H -- no --> I
  H1 --> I{"Payment mode"}
  I -- "UPI / NEFT / IMPS / cheque" --> I1["UTR or cheque no. optional, printed if given, else blank pen line"]
  I -- cash --> I2["Landlord signature required, stamp box if receipt above Rs 5,000"]
  I1 --> J
  I2 --> J{"Server validation passes?"}
  J -- no --> J1["Show errors next to fields"] --> G
  J -- yes --> K["Save rent details, old receipts REPLACED, new receipts + hash"]

  K --> L{"Use the HRA calculator?"}
  L -- yes --> L1["Basic, HRA, rent, metro"] --> L2["Exemption = smallest of 3 amounts, saved"] --> M
  L -- no --> M["Contact box: name, phone or email, consent, declaration"]

  M --> N{"Consent and contact given?"}
  N -- no --> M
  N -- yes --> O["Lead saved, scored, reasons stored"]
  O --> P["Download PDF: receipts, QR, watermark"]
  P --> Q(["User prints, landlord signs, submits to HR"])
  Q --> R["HR scans QR"]
  R --> S{"Receipt status"}
  S -- "VALID and unchanged" --> S1(["HR accepts"])
  S -- "REPLACED or changed" --> S2(["HR asks for the latest receipts"])

  O -.-> T["Admin opens /admin, logs in"]
  T --> U["Leads sorted by score, reasons, funnel, CSV export"]
  U --> V(["Sales calls high-score leads"])

  classDef user fill:#EEEDFE,stroke:#534AB7,color:#26215C
  classDef server fill:#E1F5EE,stroke:#0F6E56,color:#04342C
  classDef decision fill:#FAEEDA,stroke:#854F0B,color:#412402
  classDef outcome fill:#F1EFE8,stroke:#5F5E5A,color:#2C2C2A
  class A,F,E2,G,L1,M,Q,R,T user
  class B,E,H1,I1,I2,J1,K,L2,O,P,U server
  class C,D,E1,H,I,J,L,N,S decision
  class S1,S2,V outcome
```

## Same flow as steps

1. **Start.** A session is created and the rules are loaded. The upload box appears only if AI is on.
2. **Agreement (optional).** The local Qwen model reads it and pre-fills the form. On any failure the user types the details in.
3. **Rent details.** PAN is needed above ₹1 lakh for the period. Online payments print the UTR/cheque number or leave a pen line; cash needs a signature and, above ₹5,000, a revenue stamp.
4. **Validation.** Errors go back to the form. When valid, receipts are saved with a hash, and any older ones are marked replaced.
5. **HRA (optional).** The exemption is the smallest of the three amounts.
6. **Lead.** Consent and a phone or email are required. The lead is scored with reasons.
7. **PDF.** Two receipts per page with QR and watermark.
8. **HR.** The QR opens the verify page: valid and unchanged, or replaced.
9. **Sales.** The admin sees leads by score and exports the CSV.
