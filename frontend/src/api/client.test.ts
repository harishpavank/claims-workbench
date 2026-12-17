import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, getJson, REQUEST_TIMEOUT_MS, shouldRetryRead } from './client';

afterEach(() => vi.useRealTimers());

describe('getJson', () => {
  it('gives up after 10 seconds with a timeout error', async () => {
    vi.useFakeTimers();
    vi.stubGlobal('fetch', vi.fn((_url: string, init: RequestInit) => new Promise((_resolve, reject) => {
      init.signal!.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')));
    })));

    const request = getJson('/claims');
    const outcome = expect(request).rejects.toMatchObject({ kind: 'timeout' });
    await vi.advanceTimersByTimeAsync(REQUEST_TIMEOUT_MS - 1);
    let settled = false;
    request.catch(() => { settled = true; });
    await Promise.resolve();
    expect(settled).toBe(false);

    await vi.advanceTimersByTimeAsync(1);
    await outcome;
  });

  it('turns a ProblemDetail into an error with its code and detail', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(
      JSON.stringify({ title: 'Not found', status: 404, detail: 'Claim 9 was not found.', code: 'NOT_FOUND' }),
      { status: 404 })));

    await expect(getJson('/claims/9')).rejects.toMatchObject({
      kind: 'http', status: 404, message: 'Claim 9 was not found.', problem: { code: 'NOT_FOUND' },
    });
  });

  it('reports a network failure', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('Failed to fetch'); }));
    await expect(getJson('/claims')).rejects.toMatchObject({ kind: 'network' });
  });
});

describe('shouldRetryRead', () => {
  const http = (status: number) => new ApiError('http', 'x', status);

  it('retries timeouts, network errors and server errors up to twice', () => {
    for (const error of [new ApiError('timeout', 'x'), new ApiError('network', 'x'), http(500), http(503)]) {
      expect(shouldRetryRead(0, error)).toBe(true);
      expect(shouldRetryRead(1, error)).toBe(true);
      expect(shouldRetryRead(2, error)).toBe(false);
    }
  });

  it('does not retry answers that will not change', () => {
    for (const status of [400, 404, 409, 422]) {
      expect(shouldRetryRead(0, http(status))).toBe(false);
    }
    expect(shouldRetryRead(0, http(429))).toBe(true);
  });
});
