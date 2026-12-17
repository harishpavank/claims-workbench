import { ApiError } from '../api/client';

export function LoadingState({ label }: { label: string }) {
  return <div className="state" role="status" aria-live="polite">{label}</div>;
}

interface ErrorProps {
  what: string;
  error: unknown;
  onRetry: () => void;
  retrying?: boolean;
}

/** Shown once automatic retries have run out. The button tries again by hand. */
export function ErrorState({ what, error, onRetry, retrying = false }: ErrorProps) {
  const message = error instanceof ApiError ? error.message : 'Something went wrong.';
  return (
    <div className="state state-error" role="alert">
      <p><strong>Could not load {what}.</strong> {message}</p>
      <button type="button" className="button" onClick={onRetry} disabled={retrying}>
        {retrying ? 'Retrying…' : 'Retry'}
      </button>
    </div>
  );
}
