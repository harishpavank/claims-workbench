import { useId } from 'react';
import { useClaimEvents } from '../api/claimDetail';
import { ErrorState } from '../components/QueryStates';
import { EVENT_LABELS, eventDetailText, formatDateTime } from '../format';

export function Timeline({ claimId }: { claimId: number }) {
  const id = useId();
  const events = useClaimEvents(claimId);

  return (
    <section className="panel" aria-labelledby={`${id}-heading`}>
      <h2 id={`${id}-heading`}>Timeline</h2>
      {events.isPending ? (
        <p className="muted" role="status">Loading timeline…</p>
      ) : events.isError ? (
        <ErrorState what="the timeline" error={events.error} onRetry={() => events.refetch()}
                    retrying={events.isFetching} />
      ) : events.data.length === 0 ? (
        <p className="muted">No events yet.</p>
      ) : (
        <ol className="timeline" aria-label="Newest first">
          {events.data.map((event) => (
            <li key={event.id}>
              <time dateTime={event.occurredAt}>{formatDateTime(event.occurredAt)}</time>
              <div>
                <strong>{EVENT_LABELS[event.type] ?? event.type}</strong>
                {event.detail && <p className="timeline-detail">{eventDetailText(event.type, event.detail)}</p>}
                <p className="muted timeline-actor">{event.actor}</p>
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
