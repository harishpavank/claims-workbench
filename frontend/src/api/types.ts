// Types for the backend API (DESIGN.md section 5). Money arrives as a JSON number with two decimals;
// the frontend only displays it and never adds amounts together.

export const CLAIM_STATUSES = ['NEW', 'IN_REVIEW', 'AWAITING_INFO', 'APPROVED', 'REJECTED', 'SETTLED'] as const;
export type ClaimStatus = (typeof CLAIM_STATUSES)[number];

/** REJECTED and SETTLED claims are closed: no due date applies until they are reopened. */
export function isClosed(status: ClaimStatus): boolean {
  return status === 'REJECTED' || status === 'SETTLED';
}

export const LINES_OF_BUSINESS = ['MOTOR', 'PROPERTY'] as const;
export type LineOfBusiness = (typeof LINES_OF_BUSINESS)[number];

export interface ClaimListItem {
  id: number;
  claimNumber: string;
  status: ClaimStatus;
  market: string;
  lineOfBusiness: LineOfBusiness;
  policyNumber: string;
  claimantName: string;
  adjusterName: string;
  currency: string;
  estimatedTotalCost: number;
  paidAmount: number;
  outstandingExposure: number;
  dueAt: string;
  overdue: boolean;
  updatedAt: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CurrencyExposure {
  currency: string;
  outstandingExposure: number;
}

export interface ClaimSummary {
  countsByStatus: Record<ClaimStatus, number>;
  overdueCount: number;
  exposureByCurrency: CurrencyExposure[];
  /** Every market code that has a policy, sorted. */
  markets: string[];
}

/** Spring ProblemDetail with the added code (DESIGN.md section 5). */
export interface Problem {
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
}

export interface CaseloadQuery {
  status?: ClaimStatus;
  market?: string;
  lineOfBusiness?: LineOfBusiness;
  q?: string;
  /** Zero-based, as the API counts pages. */
  page: number;
}

export const PAGE_SIZE = 20;
