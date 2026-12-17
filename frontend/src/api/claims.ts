import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { getJson } from './client';
import type { CaseloadQuery, ClaimListItem, ClaimSummary, PageResponse } from './types';
import { PAGE_SIZE } from './types';

/** Adjusters keep the caseload open all day, so it refreshes in the background. */
const BACKGROUND_REFRESH_MS = 60_000;

/** Every claim query starts with 'claims', so invalidating that prefix refreshes all of them after a change. */
export const claimKeys = {
  all: ['claims'] as const,
  caseload: (query: CaseloadQuery) => ['claims', 'caseload', query] as const,
  summary: () => ['claims', 'summary'] as const,
  detail: (id: number) => ['claims', 'detail', id] as const,
  events: (id: number) => ['claims', 'events', id] as const,
  documents: (id: number) => ['claims', 'documents', id] as const,
  messages: (id: number) => ['claims', 'messages', id] as const,
};

export function caseloadPath(query: CaseloadQuery): string {
  const params = new URLSearchParams();
  if (query.status) params.set('status', query.status);
  if (query.market) params.set('market', query.market);
  if (query.lineOfBusiness) params.set('lineOfBusiness', query.lineOfBusiness);
  if (query.q) params.set('q', query.q);
  params.set('page', String(query.page));
  params.set('size', String(PAGE_SIZE));
  return `/claims?${params}`;
}

export function fetchCaseload(query: CaseloadQuery, signal?: AbortSignal) {
  return getJson<PageResponse<ClaimListItem>>(caseloadPath(query), signal);
}

export function fetchClaimSummary(signal?: AbortSignal) {
  return getJson<ClaimSummary>('/claims/summary', signal);
}

export function useCaseload(query: CaseloadQuery, enabled = true) {
  return useQuery({
    queryKey: claimKeys.caseload(query),
    enabled,
    queryFn: ({ signal }) => fetchCaseload(query, signal),
    // Keep showing the current page while the next one loads, so paging does not flash empty.
    placeholderData: keepPreviousData,
    refetchInterval: BACKGROUND_REFRESH_MS,
  });
}

export function useClaimSummary() {
  return useQuery({
    queryKey: claimKeys.summary(),
    queryFn: ({ signal }) => fetchClaimSummary(signal),
    refetchInterval: BACKGROUND_REFRESH_MS,
  });
}
