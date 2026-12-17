import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router';
import type { CaseloadQuery, ClaimStatus, LineOfBusiness } from '../api/types';
import { CLAIM_STATUSES, LINES_OF_BUSINESS } from '../api/types';

export type FilterChange = Partial<Omit<CaseloadQuery, 'page'>>;

/**
 * The caseload filters live in the URL, so they survive a refresh and can be bookmarked or shared.
 * The URL counts pages from 1 for people; the API counts from 0.
 *
 * @param markets the known market codes; a market in the URL that is not one of them is ignored.
 *                Leave out while the list is not known.
 */
export function parseCaseloadQuery(params: URLSearchParams, markets?: readonly string[]): CaseloadQuery {
  const market = clean(params.get('market'))?.toUpperCase();
  const status = params.get('status');
  const lineOfBusiness = params.get('lineOfBusiness');
  const page = Number.parseInt(params.get('page') ?? '', 10);
  return {
    status: CLAIM_STATUSES.includes(status as ClaimStatus) ? (status as ClaimStatus) : undefined,
    lineOfBusiness: LINES_OF_BUSINESS.includes(lineOfBusiness as LineOfBusiness)
      ? (lineOfBusiness as LineOfBusiness) : undefined,
    market: market && (!markets || markets.includes(market)) ? market : undefined,
    q: clean(params.get('q')),
    page: Number.isFinite(page) && page > 1 ? page - 1 : 0,
  };
}

export function toSearchParams(query: CaseloadQuery): URLSearchParams {
  const params = new URLSearchParams();
  if (query.status) params.set('status', query.status);
  if (query.lineOfBusiness) params.set('lineOfBusiness', query.lineOfBusiness);
  if (query.market) params.set('market', query.market);
  if (query.q) params.set('q', query.q);
  if (query.page > 0) params.set('page', String(query.page + 1));
  return params;
}

export function hasFilters(query: CaseloadQuery): boolean {
  return Boolean(query.status || query.lineOfBusiness || query.market || query.q);
}

export function useCaseloadFilters(markets?: readonly string[]) {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = useMemo(() => parseCaseloadQuery(searchParams, markets), [searchParams, markets]);
  /** True when the URL names a market that cannot be checked yet because the market list is still loading. */
  const marketUnchecked = !markets && Boolean(clean(searchParams.get('market')));

  /** Any filter change goes back to the first page. */
  const changeFilters = useCallback((change: FilterChange) => {
    const next = { ...query, ...change, page: 0 };
    next.market = clean(next.market)?.toUpperCase();
    next.q = clean(next.q);
    setSearchParams(toSearchParams(next));
  }, [query, setSearchParams]);

  const clearFilters = useCallback(() => setSearchParams(new URLSearchParams()), [setSearchParams]);

  const goToPage = useCallback((page: number) => {
    setSearchParams(toSearchParams({ ...query, page }));
  }, [query, setSearchParams]);

  return { query, marketUnchecked, search: searchParams.toString(), changeFilters, clearFilters, goToPage };
}

function clean(value: string | null | undefined): string | undefined {
  const trimmed = value?.trim();
  return trimmed ? trimmed : undefined;
}
