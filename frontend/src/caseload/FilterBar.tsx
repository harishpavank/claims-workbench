import { useId, useState, type FormEvent } from 'react';
import type { CaseloadQuery, ClaimStatus, LineOfBusiness } from '../api/types';
import { CLAIM_STATUSES, LINES_OF_BUSINESS } from '../api/types';
import { LINE_OF_BUSINESS_LABELS, marketLabel, STATUS_LABELS } from '../format';
import { hasFilters, type FilterChange } from './useCaseloadFilters';

interface Props {
  query: CaseloadQuery;
  /** Market codes from the API summary; empty while it loads or if it fails. */
  markets: readonly string[];
  onChange: (change: FilterChange) => void;
  onClear: () => void;
}

/**
 * Lists apply as soon as they change. Search applies on Enter or the Search button,
 * so typing does not reload the table on every key.
 */
export function FilterBar({ query, markets, onChange, onClear }: Props) {
  const id = useId();
  const [q, setQ] = useState(query.q ?? '');

  // Follow the URL when it changes from outside, for example Back or Clear filters.
  const [urlQ, setUrlQ] = useState(query.q);
  if (urlQ !== query.q) {
    setUrlQ(query.q);
    setQ(query.q ?? '');
  }

  // Keep the chosen market selectable even before the list arrives.
  const marketOptions = query.market && !markets.includes(query.market) ? [query.market, ...markets] : markets;

  function submit(event: FormEvent) {
    event.preventDefault();
    onChange({ q });
  }

  return (
    <form className="filters" role="search" aria-label="Filter claims" onSubmit={submit}>
      <div className="field">
        <label htmlFor={`${id}-status`}>Status</label>
        <select id={`${id}-status`} value={query.status ?? ''}
                onChange={(e) => onChange({ status: (e.target.value || undefined) as ClaimStatus | undefined })}>
          <option value="">All statuses</option>
          {CLAIM_STATUSES.map((status) => (
            <option key={status} value={status}>{STATUS_LABELS[status]}</option>
          ))}
        </select>
      </div>

      <div className="field">
        <label htmlFor={`${id}-lob`}>Line of business</label>
        <select id={`${id}-lob`} value={query.lineOfBusiness ?? ''}
                onChange={(e) => onChange({
                  lineOfBusiness: (e.target.value || undefined) as LineOfBusiness | undefined,
                })}>
          <option value="">All lines</option>
          {LINES_OF_BUSINESS.map((lob) => (
            <option key={lob} value={lob}>{LINE_OF_BUSINESS_LABELS[lob]}</option>
          ))}
        </select>
      </div>

      <div className="field">
        <label htmlFor={`${id}-market`}>Market</label>
        <select id={`${id}-market`} value={query.market ?? ''}
                onChange={(e) => onChange({ market: e.target.value || undefined })}>
          <option value="">All markets</option>
          {marketOptions.map((code) => (
            <option key={code} value={code}>{marketLabel(code)}</option>
          ))}
        </select>
      </div>

      <div className="field field-search">
        <label htmlFor={`${id}-q`}>Search</label>
        <input id={`${id}-q`} type="search" value={q} autoComplete="off" aria-describedby={`${id}-hint`}
               placeholder="Claim number, claimant or policy number"
               onChange={(e) => setQ(e.target.value)} />
      </div>

      <div className="filter-actions">
        <button type="submit" className="button button-primary">Search</button>
        {hasFilters(query) && (
          <button type="button" className="button" onClick={onClear}>Clear filters</button>
        )}
      </div>
      <p id={`${id}-hint`} className="visually-hidden">Press Enter to search.</p>
    </form>
  );
}
