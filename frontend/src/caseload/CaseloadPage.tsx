import { useCaseload, useClaimSummary } from '../api/claims';
import { ErrorState, LoadingState } from '../components/QueryStates';
import { ClaimsTable } from './ClaimsTable';
import { FilterBar } from './FilterBar';
import { Pagination } from './Pagination';
import { SummaryPanel } from './SummaryPanel';
import { hasFilters, useCaseloadFilters } from './useCaseloadFilters';

export function CaseloadPage() {
  // The summary also lists the markets. It is shared with SummaryPanel, so it is fetched once.
  const summary = useClaimSummary();
  // If the summary fails, markets in the URL are used as they are rather than blocking the table.
  const markets = summary.data?.markets;
  const { query, marketUnchecked, search, changeFilters, clearFilters, goToPage } = useCaseloadFilters(markets);
  // Wait for the market list before loading a market from the URL, so an unknown one is never sent.
  const claims = useCaseload(query, !(marketUnchecked && summary.isPending));

  return (
    <>
      <title>Caseload · Claims Workbench</title>
      <div className="page-heading">
        <h1>Caseload</h1>
        {claims.isFetching && !claims.isPending && <span className="updating" role="status">Updating…</span>}
      </div>

      <SummaryPanel />
      <FilterBar query={query} markets={markets ?? []} onChange={changeFilters} onClear={clearFilters} />

      <section aria-label="Claims" className="results">
        {claims.isPending ? (
          <LoadingState label="Loading claims…" />
        ) : claims.isError ? (
          <ErrorState what="claims" error={claims.error} onRetry={() => claims.refetch()}
                      retrying={claims.isFetching} />
        ) : claims.data.items.length === 0 ? (
          <div className="state" role="status">
            {hasFilters(query) ? (
              <>
                <p>No claims match these filters.</p>
                <button type="button" className="button" onClick={clearFilters}>Clear filters</button>
              </>
            ) : claims.data.totalElements > 0 ? (
              <>
                <p>This page is past the last claim.</p>
                <button type="button" className="button" onClick={() => goToPage(0)}>Go to first page</button>
              </>
            ) : (
              <p>There are no claims.</p>
            )}
          </div>
        ) : (
          <>
            <ClaimsTable claims={claims.data.items} caseloadSearch={search}
                         busy={claims.isPlaceholderData} />
            <Pagination page={claims.data.page} size={claims.data.size}
                        totalElements={claims.data.totalElements} totalPages={claims.data.totalPages}
                        onPage={goToPage} />
          </>
        )}
      </section>
    </>
  );
}
