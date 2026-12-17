import { useId, useState, type FormEvent } from 'react';
import { useClaimMessages, useQueueMessage, useRetryMessage } from '../api/claimDetail';
import { errorMessage } from '../api/client';
import type { MessageStatus, RepairerMessage } from '../api/types';
import { ErrorState } from '../components/QueryStates';
import { formatDateTime } from '../format';

const STATUS_TEXT: Record<MessageStatus, string> = { PENDING: 'Pending', SENT: 'Sent', FAILED: 'Failed' };

/** The message being sent, with the clientRequestId made for it. */
interface Attempt {
  clientRequestId: string;
  repairerName: string;
  body: string;
}

export function MessagesPanel({ claimId }: { claimId: number }) {
  const id = useId();
  const messages = useClaimMessages(claimId);
  const queue = useQueueMessage(claimId);
  const retry = useRetryMessage();
  const [repairerName, setRepairerName] = useState('');
  const [body, setBody] = useState('');
  const [lastAttempt, setLastAttempt] = useState<Attempt | null>(null);
  const [announcement, setAnnouncement] = useState('');
  const [missing, setMissing] = useState('');

  function submit(event: FormEvent) {
    event.preventDefault();
    setAnnouncement('');
    setMissing('');
    const name = repairerName.trim();
    const text = body.trim();
    if (!name || !text) {
      setMissing('Enter the repairer name and a message.');
      return;
    }
    // One clientRequestId per message. Sending the same message again after an error reuses it, so the
    // backend returns the first message instead of queueing a second one (DESIGN.md section 6).
    const attempt = lastAttempt && lastAttempt.repairerName === name && lastAttempt.body === text
      ? lastAttempt
      : { clientRequestId: crypto.randomUUID(), repairerName: name, body: text };
    setLastAttempt(attempt);
    queue.mutate(attempt, {
      onSuccess: () => {
        setRepairerName('');
        setBody('');
        setLastAttempt(null);
        setAnnouncement(`Message to ${name} queued.`);
      },
    });
  }

  const anyPending = messages.data?.some((message) => message.status === 'PENDING') ?? false;

  return (
    <section id="messages" className="panel" aria-labelledby={`${id}-heading`}>
      <h2 id={`${id}-heading`}>Messages to repairers</h2>

      {messages.isPending ? (
        <p className="muted" role="status">Loading messages…</p>
      ) : messages.isError ? (
        <ErrorState what="messages" error={messages.error} onRetry={() => messages.refetch()}
                    retrying={messages.isFetching} />
      ) : messages.data.length === 0 ? (
        <p className="muted">No messages yet.</p>
      ) : (
        <ul className="messages">
          {messages.data.map((message) => (
            <MessageItem key={message.id} message={message}
                         retrying={retry.isPending && retry.variables === message.id}
                         retryError={retry.isError && retry.variables === message.id ? errorMessage(retry.error) : ''}
                         onRetry={() => retry.mutate(message.id)} />
          ))}
        </ul>
      )}
      {anyPending && <p className="hint" role="status">Checking delivery…</p>}

      <form className="message-form" onSubmit={submit} noValidate>
        <div className="form-field">
          <label htmlFor={`${id}-repairer`}>Repairer</label>
          <input id={`${id}-repairer`} value={repairerName} maxLength={200} autoComplete="off" required
                 onChange={(e) => setRepairerName(e.target.value)} />
        </div>
        <div className="form-field">
          <label htmlFor={`${id}-body`}>Message</label>
          <textarea id={`${id}-body`} rows={3} value={body} maxLength={4000} required
                    onChange={(e) => setBody(e.target.value)} />
        </div>
        <div className="form-buttons">
          <button type="submit" className="button button-primary" disabled={queue.isPending}>
            {queue.isPending ? 'Sending…' : 'Send message'}
          </button>
        </div>
      </form>
      {missing && <p className="form-error" role="alert">{missing}</p>}
      {queue.isError && (
        <p className="form-error" role="alert">
          {errorMessage(queue.error)} Your message is kept; sending it again will not create a duplicate.
        </p>
      )}
      <p className="announcement" role="status">{announcement}</p>
    </section>
  );
}

interface ItemProps {
  message: RepairerMessage;
  retrying: boolean;
  retryError: string;
  onRetry: () => void;
}

function MessageItem({ message, retrying, retryError, onRetry }: ItemProps) {
  return (
    <li className={`message message-${message.status.toLowerCase()}`}>
      <div className="message-head">
        <strong>{message.repairerName}</strong>
        <span className={`message-status message-status-${message.status.toLowerCase()}`}>
          {STATUS_TEXT[message.status]}
        </span>
        <span className="muted">
          {message.status === 'SENT' && message.sentAt
            ? <>Sent <time dateTime={message.sentAt}>{formatDateTime(message.sentAt)}</time></>
            : <>Queued <time dateTime={message.createdAt}>{formatDateTime(message.createdAt)}</time>
                {message.attempts > 0 && ` · ${message.attempts} ${message.attempts === 1 ? 'attempt' : 'attempts'}`}</>}
        </span>
        {message.status === 'FAILED' && (
          <button type="button" className="button button-small" onClick={onRetry} disabled={retrying}
                  aria-label={`Retry message to ${message.repairerName}`}>
            {retrying ? 'Retrying…' : 'Retry'}
          </button>
        )}
      </div>
      <p className="message-body">{message.body}</p>
      {retryError && <p className="form-error" role="alert">{retryError}</p>}
    </li>
  );
}
