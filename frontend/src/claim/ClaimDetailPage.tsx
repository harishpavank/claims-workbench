import { Link, useLocation, useParams } from 'react-router';
import { useClaim } from '../api/claimDetail';
import { ApiError } from '../api/client';
import type { ClaimDetail } from '../api/types';
import { isClosed } from '../api/types';
import { ErrorState, LoadingState } from '../components/QueryStates';
import { formatDate, formatDateTime, formatMoney, LINE_OF_BUSINESS_LABELS, marketLabel, STATUS_LABELS } from '../format';
import { DocumentsPanel } from './DocumentsPanel';
import { MessagesPanel } from './MessagesPanel';
import { StatusActions } from './StatusActions';
import { Timeline } from './Timeline';

export function ClaimDetailPage() {
  const { id: rawId } = useParams();
  const location = useLocation();
  const validId = /^\d+$/.test(rawId ?? '');
  const id = validId ? Number(rawId) : 0;
  const claim = useClaim(id, validId);

  // Back to the caseload with the filters it had when this claim was opened.
  const caseloadSearch = (location.state as { caseloadSearch?: string } | null)?.caseloadSearch;
  const back = <p className="back"><Link to={caseloadSearch ? `/?${caseloadSearch}` : '/'}>← Back to caseload</Link></p>;

  if (!validId || (claim.isError && claim.error instanceof ApiError && claim.error.status === 404)) {
    return (
      <>
        <title>Claim not found · Claims Workbench</title>
        {back}
        <h1>Claim not found</h1>
        <p className="muted">There is no claim {rawId}. It may have been mistyped.</p>
      </>
    );
  }
  if (claim.isPending) {
    return <>{back}<LoadingState label="Loading claim…" /></>;
  }
  if (claim.isError) {
    return (
      <>
        <title>Claim · Claims Workbench</title>
        {back}
        <h1>Claim {rawId}</h1>
        <ErrorState what="this claim" error={claim.error} onRetry={() => claim.refetch()} retrying={claim.isFetching} />
      </>
    );
  }

  const data = claim.data;
  return (
    <>
      <title>{`${data.claimNumber} · Claims Workbench`}</title>
      {back}
      <ClaimHeader claim={data} />
      <ClaimFacts claim={data} />
      <div className="detail-columns">
        <div className="detail-main">
          <StatusActions claim={data} loadLatest={async () => (await claim.refetch()).data} />
          <DocumentsPanel claimId={data.id} />
          <MessagesPanel claimId={data.id} />
        </div>
        <div className="detail-side">
          <Timeline claimId={data.id} />
        </div>
      </div>
    </>
  );
}

function ClaimHeader({ claim }: { claim: ClaimDetail }) {
  return (
    <header className="claim-header">
      <h1>{claim.claimNumber}</h1>
      <span className="claim-claimant">{claim.claimant.fullName}</span>
      <span className={`status status-${claim.status.toLowerCase()}`}>{STATUS_LABELS[claim.status]}</span>
      {claim.overdue && <span className="overdue-marker">Overdue</span>}
      <span className="claim-due">
        <span className="muted">Due </span>
        {isClosed(claim.status) ? (
          <><span aria-hidden="true">—</span><span className="visually-hidden">Closed</span></>
        ) : (
          <time dateTime={claim.dueAt}>{formatDateTime(claim.dueAt)}</time>
        )}
      </span>
    </header>
  );
}

function ClaimFacts({ claim }: { claim: ClaimDetail }) {
  const money = (amount: number) => formatMoney(amount, claim.currency);
  return (
    <section className="panel facts" aria-label="Claim facts">
      <dl className="facts-grid">
        <div><dt>Policy</dt><dd>{claim.policy.policyNumber}</dd></div>
        <div><dt>Line of business</dt><dd>{LINE_OF_BUSINESS_LABELS[claim.policy.lineOfBusiness]}</dd></div>
        <div><dt>Market</dt><dd>{marketLabel(claim.policy.market)}</dd></div>
        <div><dt>Incident date</dt><dd><time dateTime={claim.incidentDate}>{formatDate(claim.incidentDate)}</time></dd></div>
        <div className="money"><dt>Cover limit</dt><dd className="num">{money(claim.policy.coverLimit)}</dd></div>
        <div className="money"><dt>Estimated total cost</dt><dd className="num">{money(claim.estimatedTotalCost)}</dd></div>
        <div className="money"><dt>Paid amount</dt><dd className="num">{money(claim.paidAmount)}</dd></div>
        <div className="money"><dt>Outstanding exposure</dt><dd className="num strong">{money(claim.outstandingExposure)}</dd></div>
      </dl>
      <div className="facts-description">
        <h2 className="summary-heading">Description</h2>
        <p>{claim.description}</p>
      </div>
    </section>
  );
}
