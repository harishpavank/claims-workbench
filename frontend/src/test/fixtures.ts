import type { ClaimDetail, ClaimListItem, ClaimSummary, PageResponse, RepairerMessage } from '../api/types';

export function claim(overrides: Partial<ClaimListItem> = {}): ClaimListItem {
  return {
    id: 1,
    claimNumber: 'CLM-100001',
    status: 'IN_REVIEW',
    market: 'GB',
    lineOfBusiness: 'MOTOR',
    policyNumber: 'GB-MOT-10001',
    claimantName: 'Oliver Bennett',
    adjusterName: 'Jordan Lee',
    currency: 'GBP',
    estimatedTotalCost: 3200,
    paidAmount: 0,
    outstandingExposure: 3200,
    dueAt: '2026-12-20T10:00:00Z',
    overdue: false,
    updatedAt: '2026-12-15T10:00:00Z',
    ...overrides,
  };
}

export function page(items: ClaimListItem[], overrides: Partial<PageResponse<ClaimListItem>> = {}) {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1, ...overrides };
}

export const summary: ClaimSummary = {
  countsByStatus: { NEW: 4, IN_REVIEW: 5, AWAITING_INFO: 3, APPROVED: 3, REJECTED: 2, SETTLED: 3 },
  overdueCount: 5,
  exposureByCurrency: [
    { currency: 'EUR', outstandingExposure: 152300 },
    { currency: 'GBP', outstandingExposure: 51600 },
  ],
  markets: ['AU', 'DE', 'FR', 'GB', 'IE', 'IN'],
};

export function claimDetail(overrides: Partial<ClaimDetail> = {}): ClaimDetail {
  return {
    id: 5,
    claimNumber: 'CLM-100005',
    status: 'IN_REVIEW',
    version: 0,
    allowedTransitions: ['AWAITING_INFO', 'APPROVED', 'REJECTED'],
    adjusterName: 'Jordan Lee',
    incidentDate: '2026-12-03',
    reportedAt: '2026-12-04T10:00:00Z',
    description: 'Storm damage to roof tiles and guttering.',
    currency: 'GBP',
    estimatedTotalCost: 42000,
    paidAmount: 0,
    outstandingExposure: 42000,
    dueAt: '2026-12-14T10:00:00Z',
    overdue: true,
    updatedAt: '2026-12-08T10:00:00Z',
    policy: {
      id: 2, policyNumber: 'GB-PRP-10002', lineOfBusiness: 'PROPERTY', market: 'GB', currency: 'GBP',
      coverLimit: 500000, startDate: '2026-07-20', endDate: '2027-07-19',
    },
    claimant: { id: 5, fullName: 'Grace Whitfield' },
    ...overrides,
  };
}

export function message(overrides: Partial<RepairerMessage> = {}): RepairerMessage {
  return {
    id: 1, claimId: 5, clientRequestId: 'req-1', repairerName: 'City Motors', body: 'Please send photos',
    status: 'SENT', attempts: 1, createdAt: '2026-12-17T05:31:31Z', sentAt: '2026-12-17T05:31:32Z',
    ...overrides,
  };
}
