-- Tax rule values (checked Dec 2026). Change values here or in the table, never in code.

INSERT INTO tax_rule_config (rule_key, rule_value, effective_from, source_url, note) VALUES
('landlord_pan_yearly_threshold', '100000', '2000-01-01',
 'https://cleartax.in/s/landlord-pan-card-mandatory-for-hra-exemption',
 'Landlord PAN needed when rent for the period exceeds this. Assumption: checked on the period entered.'),
('revenue_stamp_cash_threshold', '5000', '1899-07-01',
 'https://housing.com/news/rent-receipt-revenue-stamp/',
 'Rs. 1 revenue stamp per receipt for cash above this (Indian Stamp Act, 1899). States may differ.'),
('tds_rent_monthly_threshold', '50000', '2026-04-01',
 'https://www.incometaxindia.gov.in/documents/d/guest/faqs-on-tds-on-rent',
 'TDS on rent by individuals: section 393(1) Table Sl. No. 2, Income-tax Act 2025.'),
('hra_metro_pct', '50', '2026-04-01',
 'https://www.businesstoday.in/personal-finance/tax/story/income-tax-2026-key-rule-changes-that-increase-salaried-take-home-pay-523501-2026-04-01',
 'Old regime only.'),
('hra_non_metro_pct', '40', '2026-04-01', NULL, 'Old regime only.'),
('employee_declaration_form', 'Form 124', '2026-04-01',
 'https://www.angelone.in/news/taxation/new-hra-rules-from-april-1-2026-pan-and-rent-proof-now-mandatory',
 'Replaces Form 12BB; includes landlord relationship.'),
('score_large_hra_threshold', '150000', '2026-04-01', NULL, 'Example value; tune with sales.'),
('score_points_no_agreement', '30', '2026-04-01', NULL, NULL),
('score_points_large_hra', '25', '2026-04-01', NULL, NULL),
('score_points_high_rent', '35', '2026-04-01', NULL, NULL),
('score_points_cash_no_agreement', '15', '2026-04-01', NULL, NULL),
('score_points_both_contacts', '10', '2026-04-01', NULL, NULL),
('pattern_pan', '[A-Z]{5}[0-9]{4}[A-Z]', '2000-01-01', NULL, NULL),
('pattern_ref_upi_imps', '\d{12}', '2000-01-01', NULL, 'Format check only, not bank-verified.'),
('pattern_ref_neft', '[A-Z0-9]{16}', '2000-01-01', NULL, 'Format check only, not bank-verified.'),
('pattern_ref_cheque', '\d{6}', '2000-01-01', NULL, NULL);

-- 50% HRA cities. Four added from 1 April 2026 (Income-tax Rules, 2026).
INSERT INTO metro_city (city, effective_from, source_url) VALUES
('Mumbai',    '1990-01-01', NULL),
('Delhi',     '1990-01-01', NULL),
('Kolkata',   '1990-01-01', NULL),
('Chennai',   '1990-01-01', NULL),
('Bengaluru', '2026-04-01', 'https://www.businesstoday.in/personal-finance/tax/story/income-tax-2026-key-rule-changes-that-increase-salaried-take-home-pay-523501-2026-04-01'),
('Hyderabad', '2026-04-01', 'https://www.businesstoday.in/personal-finance/tax/story/income-tax-2026-key-rule-changes-that-increase-salaried-take-home-pay-523501-2026-04-01'),
('Pune',      '2026-04-01', 'https://www.businesstoday.in/personal-finance/tax/story/income-tax-2026-key-rule-changes-that-increase-salaried-take-home-pay-523501-2026-04-01'),
('Ahmedabad', '2026-04-01', 'https://www.businesstoday.in/personal-finance/tax/story/income-tax-2026-key-rule-changes-that-increase-salaried-take-home-pay-523501-2026-04-01');
