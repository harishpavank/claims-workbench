import { Link, useNavigate } from 'react-router';
import type { ClaimListItem } from '../api/types';
import { isClosed } from '../api/types';
import { formatDateTime, formatMoney, LINE_OF_BUSINESS_LABELS, STATUS_LABELS } from '../format';

interface Props {
  claims: ClaimListItem[];
  /** The caseload's current search string, so the claim page can link back to the same view. */
  caseloadSearch: string;
  busy?: boolean;
}

/**
 * Claims in the order the API returns them: open claims by earliest due date, closed claims last.
 * The claim number is the keyboard target; clicking anywhere else on the row does the same for a mouse.
 */
export function ClaimsTable({ claims, caseloadSearch, busy = false }: Props) {
  const navigate = useNavigate();
  const linkState = { caseloadSearch };

  return (
    <table className="claims" aria-busy={busy}>
      <caption className="visually-hidden">Claims, most urgent first</caption>
      <thead>
        <tr>
          <th scope="col">Claim</th>
          <th scope="col">Claimant</th>
          <th scope="col">Line</th>
          <th scope="col">Market</th>
          <th scope="col">Status</th>
          <th scope="col">Due</th>
          <th scope="col" className="num">Outstanding exposure</th>
        </tr>
      </thead>
      <tbody>
        {claims.map((claim) => (
          <tr key={claim.id} className={claim.overdue ? 'is-overdue' : undefined}
              onClick={(event) => {
                if ((event.target as HTMLElement).closest('a')) return;
                navigate(`/claims/${claim.id}`, { state: linkState });
              }}>
            <th scope="row">
              <Link to={`/claims/${claim.id}`} state={linkState}>{claim.claimNumber}</Link>
            </th>
            <td>{claim.claimantName}</td>
            <td>{LINE_OF_BUSINESS_LABELS[claim.lineOfBusiness]}</td>
            <td>{claim.market}</td>
            <td><span className={`status status-${claim.status.toLowerCase()}`}>{STATUS_LABELS[claim.status]}</span></td>
            <td>
              {isClosed(claim.status) ? (
                <>
                  <span aria-hidden="true" className="muted">—</span>
                  <span className="visually-hidden">Closed</span>
                </>
              ) : (
                <span className="due">
                  <time dateTime={claim.dueAt}>{formatDateTime(claim.dueAt)}</time>
                  {claim.overdue && <span className="overdue-marker">Overdue</span>}
                </span>
              )}
            </td>
            <td className="num">{formatMoney(claim.outstandingExposure, claim.currency)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
