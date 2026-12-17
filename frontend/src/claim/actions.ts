import type { ClaimDetail, ClaimStatus } from '../api/types';
import { formatMoney, STATUS_LABELS } from '../format';

export type ActionField = 'reason' | 'paidAmount' | 'authorisedBy' | 'estimatedTotalCost';

export interface StatusAction {
  from: ClaimStatus;
  to: ClaimStatus;
  /** Button text. */
  label: string;
  /** What the submit button says once the form is open. */
  submitLabel: string;
  /** The fields this move needs (DESIGN.md section 4). The backend checks them; this only shapes the form. */
  fields: ActionField[];
  /** Announced when the change is saved. */
  done: string;
  note?: string;
  /** For an action with no fields: the question the form asks before it is confirmed. */
  question?: (claim: ClaimDetail) => string;
}

/**
 * Labels and form fields for each move. This does not decide which moves are allowed: buttons are shown
 * only for the claim's allowedTransitions from the API, and the backend enforces every rule.
 */
const ACTIONS: Record<string, Omit<StatusAction, 'from' | 'to'>> = {
  'NEW>IN_REVIEW': {
    label: 'Start review', submitLabel: 'Start review', fields: [], done: 'Review started.',
    question: () => 'Start reviewing this claim?',
  },
  'IN_REVIEW>AWAITING_INFO': {
    label: 'Ask for information', submitLabel: 'Ask for information', fields: ['reason'],
    done: 'Claim is now awaiting information.',
  },
  'IN_REVIEW>APPROVED': {
    label: 'Approve', submitLabel: 'Approve claim', fields: [], done: 'Claim approved.',
    question: (claim) =>
      `Approve this claim with an estimated cost of ${formatMoney(claim.estimatedTotalCost, claim.currency)}?`,
  },
  'IN_REVIEW>REJECTED': { label: 'Reject', submitLabel: 'Reject claim', fields: ['reason'], done: 'Claim rejected.' },
  'AWAITING_INFO>IN_REVIEW': {
    label: 'Resume review', submitLabel: 'Resume review', fields: [], done: 'Review resumed.',
    question: () => 'Resume the review of this claim?',
  },
  'AWAITING_INFO>REJECTED': {
    label: 'Reject', submitLabel: 'Reject claim', fields: ['reason'], done: 'Claim rejected.',
  },
  'APPROVED>SETTLED': { label: 'Settle', submitLabel: 'Settle claim', fields: ['paidAmount'], done: 'Claim settled.' },
  'APPROVED>IN_REVIEW': {
    label: 'Send back to review', submitLabel: 'Send back to review', fields: ['reason'],
    done: 'Claim sent back to review.',
  },
  'REJECTED>IN_REVIEW': {
    label: 'Reopen', submitLabel: 'Reopen claim', fields: ['reason'], done: 'Claim reopened.',
    note: 'New evidence must be uploaded under Documents before a rejected claim can be reopened.',
  },
  'SETTLED>IN_REVIEW': {
    label: 'Reopen', submitLabel: 'Reopen claim', fields: ['reason', 'authorisedBy', 'estimatedTotalCost'],
    done: 'Claim reopened.',
    note: 'Reopening a settled claim needs an approver and a new estimate. The amount already paid is kept.',
  },
};

export function statusAction(from: ClaimStatus, to: ClaimStatus): StatusAction {
  const known = ACTIONS[`${from}>${to}`];
  if (known) return { from, to, ...known };
  // A move the API allows that this screen has no wording for yet.
  return {
    from, to, label: `Move to ${STATUS_LABELS[to]}`, submitLabel: `Move to ${STATUS_LABELS[to]}`,
    fields: ['reason'], done: `Claim moved to ${STATUS_LABELS[to]}.`,
  };
}

/** Money as typed: digits with up to two decimals, such as 5200 or 5200.50. */
export function parseMoney(text: string): number | undefined {
  const trimmed = text.trim().replace(/,/g, '');
  return /^\d{1,17}(\.\d{1,2})?$/.test(trimmed) ? Number(trimmed) : undefined;
}
