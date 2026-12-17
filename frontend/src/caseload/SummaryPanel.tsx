import { useClaimSummary } from '../api/claims';
import { CLAIM_STATUSES } from '../api/types';
import { ErrorState } from '../components/QueryStates';
import { formatMoney, STATUS_LABELS } from '../format';

/** Overdue count, counts by status, and exposure per currency. Currencies are never added together. */
export function SummaryPanel() {
  const summary = useClaimSummary();

  if (summary.isPending) {
    return <section className="summary summary-loading" aria-label="Summary" aria-busy="true">
      <p role="status">Loading summary…</p>
    </section>;
  }
  if (summary.isError) {
    return <section className="summary" aria-label="Summary">
      <ErrorState what="the summary" error={summary.error} onRetry={() => summary.refetch()}
                  retrying={summary.isFetching} />
    </section>;
  }

  const { overdueCount, countsByStatus, exposureByCurrency } = summary.data;
  return (
    <section className="summary" aria-label="Summary">
      <div className={`summary-block summary-overdue${overdueCount > 0 ? ' has-overdue' : ''}`}>
        <span className="summary-figure">{overdueCount}</span>
        <span className="summary-label">Overdue</span>
      </div>

      <div className="summary-block">
        <h2 className="summary-heading">By status</h2>
        <dl className="status-counts">
          {CLAIM_STATUSES.map((status) => (
            <div key={status} className="status-count">
              <dt>{STATUS_LABELS[status]}</dt>
              <dd>{countsByStatus[status] ?? 0}</dd>
            </div>
          ))}
        </dl>
      </div>

      <div className="summary-block summary-exposure">
        <h2 className="summary-heading">Outstanding exposure</h2>
        {exposureByCurrency.length === 0 ? (
          <p className="muted">None</p>
        ) : (
          <ul aria-describedby="exposure-note">
            {exposureByCurrency.map((row) => (
              <li key={row.currency} className="num">{formatMoney(row.outstandingExposure, row.currency)}</li>
            ))}
          </ul>
        )}
        <p id="exposure-note" className="hint">Shown per currency</p>
      </div>
    </section>
  );
}
