import { useEffect, useId, useRef, useState, type FormEvent } from 'react';
import { useChangeStatus, useUpdateEstimate } from '../api/claimDetail';
import { errorMessage, isStaleVersion, problemCode } from '../api/client';
import type { ClaimDetail, StatusChangeRequest } from '../api/types';
import { isClosed } from '../api/types';
import { formatMoney, STATUS_LABELS } from '../format';
import { parseMoney, statusAction, type ActionField, type StatusAction } from './actions';

type OpenForm = { kind: 'status'; action: StatusAction } | { kind: 'estimate' };

interface Props {
  claim: ClaimDetail;
  /** Fetches the claim again and resolves with the latest copy. */
  loadLatest: () => Promise<ClaimDetail | undefined>;
}

export function StatusActions({ claim, loadLatest }: Props) {
  const headingId = useId();
  const [open, setOpen] = useState<OpenForm | null>(null);
  const [announcement, setAnnouncement] = useState('');
  const actions = claim.allowedTransitions.map((to) => statusAction(claim.status, to));
  const canChangeEstimate = !isClosed(claim.status);

  function start(form: OpenForm) {
    setAnnouncement('');
    setOpen(form);
  }

  return (
    <section className="panel" aria-labelledby={headingId}>
      <h2 id={headingId}>Actions</h2>
      <div className="action-buttons">
        {actions.map((action) => (
          <button key={action.to} type="button" className="button" disabled={open !== null}
                  onClick={() => start({ kind: 'status', action })}>
            {action.label}
          </button>
        ))}
        {canChangeEstimate && (
          <button type="button" className="button" disabled={open !== null}
                  onClick={() => start({ kind: 'estimate' })}>
            Change estimate
          </button>
        )}
        {actions.length === 0 && !canChangeEstimate && <p className="muted">No actions are available.</p>}
      </div>

      {open && (
        <ActionForm key={open.kind === 'status' ? open.action.to : 'estimate'} claim={claim} form={open}
                    loadLatest={loadLatest}
                    onCancel={() => setOpen(null)}
                    onDone={(message) => { setOpen(null); setAnnouncement(message); }} />
      )}
      <p className="announcement" role="status">{announcement}</p>
    </section>
  );
}

const FIELD_LABELS: Record<ActionField, string> = {
  reason: 'Reason',
  paidAmount: 'Total paid to date',
  authorisedBy: 'Authorised by',
  estimatedTotalCost: 'New estimated total cost',
};

interface FormProps {
  claim: ClaimDetail;
  form: OpenForm;
  loadLatest: () => Promise<ClaimDetail | undefined>;
  onCancel: () => void;
  onDone: (message: string) => void;
}

function ActionForm({ claim, form, loadLatest, onCancel, onDone }: FormProps) {
  const id = useId();
  const changeStatus = useChangeStatus(claim.id);
  const updateEstimate = useUpdateEstimate(claim.id);
  const mutation = form.kind === 'status' ? changeStatus : updateEstimate;

  // The version this form is based on, taken when it opens. A background refresh does not change it:
  // a newer version on screen is pointed out, never swapped in quietly.
  const [baseVersion, setBaseVersion] = useState(claim.version);
  const [values, setValues] = useState<Record<ActionField, string>>(
    { reason: '', paidAmount: '', authorisedBy: '', estimatedTotalCost: '' });
  const [fieldError, setFieldError] = useState('');
  const [loadingLatest, setLoadingLatest] = useState(false);
  const firstControl = useRef<HTMLInputElement & HTMLTextAreaElement & HTMLButtonElement>(null);

  useEffect(() => firstControl.current?.focus(), []);

  const fields: ActionField[] = form.kind === 'status' ? form.action.fields : ['estimatedTotalCost'];
  const title = form.kind === 'status' ? form.action.label : 'Change estimate';
  const submitLabel = form.kind === 'status' ? form.action.submitLabel : 'Save estimate';
  const stillAvailable = form.kind === 'status'
    ? claim.status === form.action.from && claim.allowedTransitions.includes(form.action.to)
    : !isClosed(claim.status);
  const conflict = isStaleVersion(mutation.error);
  const changedMeanwhile = !conflict && claim.version !== baseVersion;
  const otherError = mutation.isError && !conflict ? mutation.error : null;

  async function reloadLatest() {
    setLoadingLatest(true);
    try {
      const latest = await loadLatest();
      if (latest) {
        setBaseVersion(latest.version);
        mutation.reset();
      }
    } finally {
      setLoadingLatest(false);
    }
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    setFieldError('');
    const money: Partial<Record<ActionField, number>> = {};
    for (const field of ['paidAmount', 'estimatedTotalCost'] as const) {
      if (!fields.includes(field)) continue;
      const amount = parseMoney(values[field]);
      if (amount === undefined) {
        setFieldError(`${FIELD_LABELS[field]}: enter an amount such as 5200 or 5200.50.`);
        return;
      }
      money[field] = amount;
    }

    if (form.kind === 'estimate') {
      updateEstimate.mutate({ estimatedTotalCost: money.estimatedTotalCost!, version: baseVersion },
        { onSuccess: () => onDone('Estimate saved.') });
      return;
    }
    const request: StatusChangeRequest = { toStatus: form.action.to, version: baseVersion };
    if (fields.includes('reason')) request.reason = values.reason.trim();
    if (fields.includes('authorisedBy')) request.authorisedBy = values.authorisedBy.trim();
    if (money.paidAmount !== undefined) request.paidAmount = money.paidAmount;
    if (money.estimatedTotalCost !== undefined) request.estimatedTotalCost = money.estimatedTotalCost;
    changeStatus.mutate(request, { onSuccess: () => onDone(form.action.done) });
  }

  function hint(field: ActionField): string | undefined {
    if (field === 'paidAmount') {
      return `In ${claim.currency}. Paid so far ${formatMoney(claim.paidAmount, claim.currency)}; `
        + `cover limit ${formatMoney(claim.policy.coverLimit, claim.currency)}.`;
    }
    if (field === 'estimatedTotalCost') {
      return `In ${claim.currency}. Current estimate ${formatMoney(claim.estimatedTotalCost, claim.currency)}; `
        + `already paid ${formatMoney(claim.paidAmount, claim.currency)}.`;
    }
    return undefined;
  }

  return (
    <form className="action-form" aria-labelledby={`${id}-title`} onSubmit={submit} noValidate>
      <h3 id={`${id}-title`}>{title}</h3>
      {form.kind === 'status' && form.action.note && <p className="note">{form.action.note}</p>}
      {form.kind === 'status' && fields.length === 0 && (
        <p>{form.action.question?.(claim) ?? `${form.action.label} this claim?`}</p>
      )}

      {fields.map((field, index) => {
        const inputId = `${id}-${field}`;
        const hintText = hint(field);
        const common = {
          id: inputId,
          value: values[field],
          required: true,
          readOnly: !stillAvailable,
          'aria-describedby': hintText ? `${inputId}-hint` : undefined,
          ref: index === 0 ? firstControl : undefined,
          onChange: (e: { target: { value: string } }) => setValues((v) => ({ ...v, [field]: e.target.value })),
        };
        return (
          <div key={field} className="form-field">
            <label htmlFor={inputId}>{FIELD_LABELS[field]}</label>
            {field === 'reason'
              ? <textarea rows={3} maxLength={2000} {...common} />
              : <input type="text" autoComplete="off"
                       inputMode={field === 'authorisedBy' ? 'text' : 'decimal'} maxLength={field === 'authorisedBy' ? 200 : 20}
                       {...common} />}
            {hintText && <p id={`${inputId}-hint`} className="hint">{hintText}</p>}
          </div>
        );
      })}

      {fieldError && <p className="form-error" role="alert">{fieldError}</p>}

      {(conflict || (changedMeanwhile && stillAvailable)) && (
        <div className="form-error" role="alert">
          <p>
            <strong>Someone else changed this claim{conflict ? '' : ' while this form was open'}.</strong>{' '}
            Your changes have not been saved, and what you typed is kept. Load the latest version, check it,
            then submit again.
          </p>
          <button type="button" className="button" onClick={reloadLatest} disabled={loadingLatest}>
            {loadingLatest ? 'Loading…' : 'Load latest version'}
          </button>
        </div>
      )}

      {!stillAvailable && !conflict && (
        <div className="form-error" role="alert">
          <p>
            <strong>{title} is no longer available.</strong> This claim is now {STATUS_LABELS[claim.status]}.
            {fields.length > 0 && ' What you typed is still below, so you can copy it.'} Cancel to choose
            another action.
          </p>
        </div>
      )}

      {otherError && (
        <div className="form-error" role="alert">
          <p>{errorMessage(otherError)}</p>
          {problemCode(otherError) === 'EVIDENCE_REQUIRED' && <p><a href="#documents">Go to Documents</a></p>}
        </div>
      )}

      <div className="form-buttons">
        <button type="submit" className="button button-primary"
                ref={fields.length === 0 ? firstControl : undefined}
                disabled={mutation.isPending || !stillAvailable || conflict || changedMeanwhile}>
          {mutation.isPending ? 'Saving…' : submitLabel}
        </button>
        <button type="button" className="button" onClick={onCancel} disabled={mutation.isPending}>Cancel</button>
      </div>
    </form>
  );
}
