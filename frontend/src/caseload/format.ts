import type { ClaimStatus, LineOfBusiness } from '../api/types';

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
