export type PaymentMode = 'CASH' | 'UPI' | 'NEFT' | 'IMPS' | 'CHEQUE';
export type Frequency = 'MONTHLY' | 'QUARTERLY';
export type Relationship = 'NONE' | 'PARENT' | 'SPOUSE' | 'SIBLING' | 'OTHER_RELATIVE';

export interface PaymentRow {
  periodStart: string; // YYYY-MM
  paidOn: string; // YYYY-MM-DD or ''
  reference: string;
}

export interface RentForm {
  tenantName: string;
  landlordName: string;
  landlordAddress: string;
  monthlyRent: string;
  startMonth: string;
  endMonth: string;
  city: string;
  landlordPan: string;
  landlordNoPan: boolean;
  landlordRelationship: Relationship;
  paymentMode: PaymentMode;
  frequency: Frequency;
  hasAgreement: boolean;
  aiExtracted: boolean;
  agreementRent: string;
}

export interface Issue {
  field: string;
  message: string;
}

export interface ReceiptPreview {
  periodStart: string;
  periodEnd: string;
  amount: number;
  paidOn: string | null;
  reference: string | null;
  stampRequired: boolean;
}

export interface ValidationResponse {
  ok: boolean;
  errors: Issue[];
  warnings: Issue[];
  panRequired: boolean;
  panReason: string | null;
  totalRent: number;
  preview: ReceiptPreview[];
}

export interface HraResponse {
  hraReceived: number;
  rentMinus10PctBasic: number;
  pctOfBasic: number;
  pctUsed: number;
  exemption: number;
  limitingFactor: 'HRA_RECEIVED' | 'RENT_MINUS_10_PCT_BASIC' | 'PCT_OF_BASIC';
  taxableHra: number;
  note: string;
}

export interface ExtractResponse {
  tenantName: string | null;
  landlordName: string | null;
  landlordAddress: string | null;
  monthlyRent: number | null;
  startMonth: string | null;
  city: string | null;
}

export interface RulesResponse {
  thresholds: Record<string, number | string>;
  metroCities: { city: string; effectiveFrom: string }[];
  aiEnabled: boolean;
}

export interface VerifyResponse {
  receiptNo: string;
  status: 'VALID' | 'REPLACED';
  integrityOk: boolean;
  tenantName: string;
  landlordName: string;
  landlordPan: string | null;
  period: string;
  amount: number;
  paymentMode: string;
  paymentRef: string | null;
  amountSource: string;
  generatedAt: string;
  note: string;
}

export interface AdminLead {
  id: string;
  name: string;
  phone: string | null;
  email: string | null;
  score: number;
  leadTypes: string[];
  reasons: string[];
  createdAt: string;
  city: string | null;
  monthlyRent: number | null;
  hasAgreement: boolean | null;
  paymentMode: string | null;
  landlordPan: string | null;
  hraExemption: number | null;
}
