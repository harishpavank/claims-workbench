import type { ClaimEventType, ClaimStatus, LineOfBusiness } from './api/types';

export const STATUS_LABELS: Record<ClaimStatus, string> = {
  NEW: 'New',
  IN_REVIEW: 'In review',
  AWAITING_INFO: 'Awaiting info',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  SETTLED: 'Settled',
};

export const LINE_OF_BUSINESS_LABELS: Record<LineOfBusiness, string> = {
  MOTOR: 'Motor',
  PROPERTY: 'Property',
};

/** Shows the currency code, not a symbol: "$" alone could be AUD or another dollar. */
export function formatMoney(amount: number, currency: string): string {
  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency,
    currencyDisplay: 'code',
  }).format(amount);
}

const regionNames = new Intl.DisplayNames(undefined, { type: 'region', fallback: 'none' });

/** "Ireland (IE)". A code the browser does not know as a region is shown as the code alone. */
export function marketLabel(code: string): string {
  let name: string | undefined;
  try {
    name = regionNames.of(code);
  } catch {
    name = undefined; // not a well-formed region code
  }
  return name && name !== code ? `${name} (${code})` : code;
}

const dueFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

export function formatDateTime(iso: string): string {
  return dueFormat.format(new Date(iso));
}

/** A date with no time, such as an incident date ("2026-12-01"), shown without any time-zone shift. */
const dateOnlyFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' });

export function formatDate(isoDate: string): string {
  return dateOnlyFormat.format(new Date(`${isoDate}T00:00:00Z`));
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

const STATUS_CODE = /\b(NEW|IN_REVIEW|AWAITING_INFO|APPROVED|REJECTED|SETTLED)\b/g;

/**
 * For display only: shows status codes in a status event's text as labels, for example
 * "From IN_REVIEW to REJECTED; reason: …" as "From In review to Rejected; reason: …".
 * Only the first part, before "; ", is about statuses; the reason and other parts were typed by people
 * and are shown as written.
 */
export function eventDetailText(type: ClaimEventType, detail: string): string {
  if (type !== 'STATUS_CHANGED' && type !== 'CLAIM_REOPENED') return detail;
  const split = detail.indexOf('; ');
  const head = split === -1 ? detail : detail.slice(0, split);
  const rest = split === -1 ? '' : detail.slice(split);
  return head.replace(STATUS_CODE, (code) => STATUS_LABELS[code as ClaimStatus]) + rest;
}

export const EVENT_LABELS: Record<ClaimEventType, string> = {
  CLAIM_RECEIVED: 'Claim received',
  STATUS_CHANGED: 'Status changed',
  CLAIM_REOPENED: 'Claim reopened',
  ESTIMATE_UPDATED: 'Estimate changed',
  DOCUMENT_ADDED: 'Document added',
  MESSAGE_QUEUED: 'Message queued',
};
