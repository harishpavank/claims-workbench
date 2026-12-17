import type { Problem } from './types';

export const API_BASE = '/api/v1';
export const REQUEST_TIMEOUT_MS = 10_000;

export type ApiErrorKind = 'timeout' | 'network' | 'http';

export class ApiError extends Error {
  readonly kind: ApiErrorKind;
  readonly status?: number;
  readonly problem?: Problem;

  constructor(kind: ApiErrorKind, message: string, status?: number, problem?: Problem) {
    super(message);
    this.name = 'ApiError';
    this.kind = kind;
    this.status = status;
    this.problem = problem;
  }
}

/**
 * GETs JSON from the API. Gives up after 10 seconds. Also stops when the caller's signal aborts,
 * for example when TanStack Query cancels a query that is no longer needed.
 */
export async function getJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  const controller = new AbortController();
  let timedOut = false;
  const timer = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, REQUEST_TIMEOUT_MS);
  const onCallerAbort = () => controller.abort(signal?.reason);
  signal?.addEventListener('abort', onCallerAbort, { once: true });

  let response: Response;
  try {
    response = await fetch(API_BASE + path, {
      headers: { Accept: 'application/json' },
      signal: controller.signal,
    });
  } catch (error) {
    if (timedOut) {
      throw new ApiError('timeout', 'The server did not respond within 10 seconds.');
    }
    if (signal?.aborted) {
      throw error; // cancelled by the caller, not a failure to show
    }
    throw new ApiError('network', 'Could not reach the server. Check your connection and try again.');
  } finally {
    clearTimeout(timer);
    signal?.removeEventListener('abort', onCallerAbort);
  }

  if (!response.ok) {
    const problem = await readProblem(response);
    throw new ApiError('http', problem?.detail ?? problem?.title ?? `The server returned an error (${response.status}).`,
      response.status, problem);
  }
  return (await response.json()) as T;
}

async function readProblem(response: Response): Promise<Problem | undefined> {
  try {
    return (await response.json()) as Problem;
  } catch {
    return undefined;
  }
}

/**
 * Reads are retried automatically (DESIGN.md section 6), up to twice, after a timeout, a network error or a
 * server error. A 4xx answer will not change on retry, except 408 and 429.
 */
export function shouldRetryRead(failureCount: number, error: unknown): boolean {
  if (error instanceof ApiError && error.kind === 'http' && error.status !== undefined
      && error.status >= 400 && error.status < 500 && error.status !== 408 && error.status !== 429) {
    return false;
  }
  return failureCount < 2;
}
