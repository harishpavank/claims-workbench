import type { ClaimListItem, ClaimSummary, PageResponse } from '../api/types';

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
