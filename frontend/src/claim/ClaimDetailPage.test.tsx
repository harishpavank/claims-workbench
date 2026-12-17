import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import type { ClaimDetail, RepairerMessage } from '../api/types';
import { claimDetail, message } from '../test/fixtures';
import { jsonResponse, mockApi, renderAt, requestedUrls, sentBodies } from '../test/render';
import { ClaimDetailPage } from './ClaimDetailPage';

const BASE = '/api/v1/claims/5';

interface Options {
  claim?: () => ClaimDetail;
  messages?: () => RepairerMessage[];
  extra?: Parameters<typeof mockApi>[0];
}

function detailApi({ claim = () => claimDetail(), messages = () => [], extra = {} }: Options = {}) {
  return mockApi({
    [`GET ${BASE}`]: () => jsonResponse(claim()),
    [`GET ${BASE}/events`]: () => jsonResponse([
      { id: 3, type: 'STATUS_CHANGED', actor: 'Jordan Lee', detail: 'From AWAITING_INFO to IN_REVIEW; reason: NEW photos received', occurredAt: '2026-12-09T10:00:00Z' },
      { id: 2, type: 'STATUS_CHANGED', actor: 'Jordan Lee', detail: 'Status changed to IN_REVIEW', occurredAt: '2026-12-08T10:00:00Z' },
      { id: 1, type: 'CLAIM_RECEIVED', actor: 'Intake system', detail: 'Claim received from intake', occurredAt: '2026-12-04T10:00:00Z' },
    ]),
    [`GET ${BASE}/documents`]: () => jsonResponse([]),
    [`GET ${BASE}/messages`]: () => jsonResponse(messages()),
    ...extra,
  });
}

function renderClaim(url = '/claims/5') {
  return renderAt(<ClaimDetailPage />, url, '/claims/:id');
}

const actions = () => screen.getByRole('region', { name: 'Actions' });

/** Waits for the claim to load, then finds an action button. */
async function actionButton(name: string) {
  return within(await screen.findByRole('region', { name: 'Actions' })).getByRole('button', { name });
}

describe('Claim detail: header and facts', () => {
  it('shows the claim, its money with currency and the timeline', async () => {
    detailApi();
    renderClaim();

    expect(await screen.findByRole('heading', { level: 1, name: 'CLM-100005' })).toBeInTheDocument();
    expect(screen.getByText('Grace Whitfield')).toBeInTheDocument();
    expect(screen.getByText('Overdue')).toBeInTheDocument();
    const facts = screen.getByRole('region', { name: 'Claim facts' });
    expect(facts).toHaveTextContent('GB-PRP-10002');
    expect(facts).toHaveTextContent('United Kingdom (GB)');
    expect(facts).toHaveTextContent(/Cover limit\s*GBP\s500,000\.00/);
    expect(facts).toHaveTextContent(/Outstanding exposure\s*GBP\s42,000\.00/);
    expect(await screen.findByText('Claim received')).toBeInTheDocument();
  });

  it('shows status labels, not codes, in the timeline', async () => {
    detailApi();
    renderClaim();

    const timeline = await screen.findByRole('region', { name: 'Timeline' });
    await within(timeline).findByText('Claim received');
    expect(within(timeline).getByText('From Awaiting info to In review; reason: NEW photos received')).toBeInTheDocument();
    expect(within(timeline).getByText('Status changed to In review')).toBeInTheDocument();
    expect(timeline).not.toHaveTextContent(/IN_REVIEW|AWAITING_INFO/);
  });

  it('shows a dash for the due date of a closed claim, read out as "Closed"', async () => {
    detailApi({ claim: () => claimDetail({ status: 'SETTLED', overdue: false, allowedTransitions: ['IN_REVIEW'] }) });
    renderClaim();

    await screen.findByRole('heading', { level: 1, name: 'CLM-100005' });
    expect(screen.getByText('Closed')).toHaveClass('visually-hidden');
    expect(screen.queryByText('Overdue')).not.toBeInTheDocument();
  });

  it('keeps the caseload filters in the back link', async () => {
    detailApi();
    renderAt(<ClaimDetailPage />, '/claims/5', '/claims/:id');
    await screen.findByRole('heading', { level: 1, name: 'CLM-100005' });
    expect(screen.getByRole('link', { name: '← Back to caseload' })).toHaveAttribute('href', '/');
  });
});

describe('Claim detail: states', () => {
  it('shows not found for an unknown claim', async () => {
    mockApi({
      [`GET /api/v1/claims/999`]: () => jsonResponse({ title: 'Not found', status: 404, code: 'NOT_FOUND' }, 404),
    });
    renderClaim('/claims/999');

    expect(await screen.findByRole('heading', { name: 'Claim not found' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '← Back to caseload' })).toBeInTheDocument();
  });

  it('shows not found for an id that is not a number, without asking the server', async () => {
    const fetchMock = mockApi({});
    renderClaim('/claims/abc');

    expect(screen.getByRole('heading', { name: 'Claim not found' })).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('shows an error with Retry when the claim cannot be loaded', async () => {
    mockApi({ [`GET ${BASE}`]: () => jsonResponse({ title: 'Error', status: 500, detail: 'Database unavailable.' }, 500) });
    renderClaim();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Could not load this claim. Database unavailable.');
    expect(within(alert).getByRole('button', { name: 'Retry' })).toBeInTheDocument();
  });
});

describe('Claim detail: status actions', () => {
  it('shows only the actions the API allows', async () => {
    detailApi();
    renderClaim();
    await screen.findByRole('heading', { level: 1, name: 'CLM-100005' });

    const buttons = within(actions()).getAllByRole('button').map((b) => b.textContent);
    expect(buttons).toEqual(['Ask for information', 'Approve', 'Reject', 'Change estimate']);
  });

  it('offers only Reopen on a settled claim, and no estimate change', async () => {
    detailApi({ claim: () => claimDetail({ status: 'SETTLED', overdue: false, allowedTransitions: ['IN_REVIEW'] }) });
    renderClaim();
    await screen.findByRole('heading', { level: 1, name: 'CLM-100005' });

    const buttons = within(actions()).getAllByRole('button').map((b) => b.textContent);
    expect(buttons).toEqual(['Reopen']);
  });

  it('asks only for the fields each action needs', async () => {
    const user = userEvent.setup();
    detailApi({ claim: () => claimDetail({ status: 'SETTLED', overdue: false, allowedTransitions: ['IN_REVIEW'] }) });
    renderClaim();
    await user.click(await actionButton('Reopen'));

    const form = within(actions()).getByRole('form', { name: 'Reopen' });
    expect(within(form).getByLabelText('Reason')).toHaveFocus();
    expect(within(form).getByLabelText('Authorised by')).toBeInTheDocument();
    expect(within(form).getByLabelText('New estimated total cost')).toBeInTheDocument();
    expect(within(form).queryByLabelText('Total paid to date')).not.toBeInTheDocument();
  });

  it('tells the user that a rejected claim needs new evidence, and shows EVIDENCE_REQUIRED next to the form', async () => {
    const user = userEvent.setup();
    detailApi({
      claim: () => claimDetail({ status: 'REJECTED', overdue: false, allowedTransitions: ['IN_REVIEW'] }),
      extra: {
        [`POST ${BASE}/status-transitions`]: () => jsonResponse({
          title: 'New evidence required', status: 422, code: 'EVIDENCE_REQUIRED',
          detail: 'Upload a document with the new evidence before reopening this rejected claim.',
        }, 422),
      },
    });
    renderClaim();
    await user.click(await actionButton('Reopen'));

    const form = within(actions()).getByRole('form', { name: 'Reopen' });
    expect(form).toHaveTextContent('New evidence must be uploaded under Documents before a rejected claim can be reopened.');
    await user.type(within(form).getByLabelText('Reason'), 'Appeal');
    await user.click(within(form).getByRole('button', { name: 'Reopen claim' }));

    const alert = await within(form).findByRole('alert');
    expect(alert).toHaveTextContent('Upload a document with the new evidence');
    expect(within(alert).getByRole('link', { name: 'Go to Documents' })).toHaveAttribute('href', '#documents');
  });

  it('asks a specific question, with the estimate, before approving', async () => {
    const user = userEvent.setup();
    detailApi({ claim: () => claimDetail({ currency: 'EUR', estimatedTotalCost: 7400 }) });
    renderClaim();
    await user.click(await actionButton('Approve'));

    const form = within(actions()).getByRole('form', { name: 'Approve' });
    expect(form).toHaveTextContent(/Approve this claim with an estimated cost of EUR\s7,400\.00\?/);
    expect(form).not.toHaveTextContent('Confirm that you want to continue.');
    expect(within(form).getByRole('button', { name: 'Approve claim' })).toHaveFocus();
  });

  it('after loading the latest version, says clearly when the action is gone and keeps the typed text', async () => {
    const user = userEvent.setup();
    let stored = claimDetail();
    const fetchMock = detailApi({
      claim: () => stored,
      extra: {
        [`POST ${BASE}/status-transitions`]: () => jsonResponse(
          { title: 'Claim was changed by someone else', status: 409, code: 'STALE_VERSION' }, 409),
      },
    });
    renderClaim();
    await user.click(await actionButton('Ask for information'));
    const form = within(actions()).getByRole('form', { name: 'Ask for information' });
    await user.type(within(form).getByLabelText('Reason'), 'Please send the repair invoice');

    // Meanwhile a colleague approved the claim.
    stored = claimDetail({ status: 'APPROVED', version: 1, allowedTransitions: ['SETTLED', 'IN_REVIEW'] });
    await user.click(within(form).getByRole('button', { name: 'Ask for information' }));
    await user.click(await within(form).findByRole('button', { name: 'Load latest version' }));

    const alert = await within(form).findByText(/Ask for information is no longer available/);
    expect(alert.closest('[role="alert"]')).toHaveTextContent(
      'This claim is now Approved. What you typed is still below, so you can copy it.');
    const reason = within(form).getByLabelText('Reason');
    expect(reason).toHaveValue('Please send the repair invoice');
    expect(reason).toHaveAttribute('readonly');
    expect(within(form).getByRole('button', { name: 'Ask for information' })).toBeDisabled();
    expect(within(form).getByRole('button', { name: 'Cancel' })).toBeEnabled();
    expect(sentBodies(fetchMock, 'POST', `${BASE}/status-transitions`)).toHaveLength(1);
  });

  it('sends the version it saw, disables the button while saving, then refreshes', async () => {
    const user = userEvent.setup();
    let release: (response: Response) => void = () => {};
    let stored = claimDetail();
    const fetchMock = detailApi({
      claim: () => stored,
      extra: {
        [`POST ${BASE}/status-transitions`]: () => new Promise<Response>((resolve) => { release = resolve; }),
      },
    });
    renderClaim();
    await user.click(await actionButton('Approve'));
    await user.click(within(actions()).getByRole('button', { name: 'Approve claim' }));

    expect(within(actions()).getByRole('button', { name: 'Saving…' })).toBeDisabled();
    expect(sentBodies(fetchMock, 'POST', `${BASE}/status-transitions`)).toEqual([{ toStatus: 'APPROVED', version: 0 }]);

    const loadsBefore = requestedUrls(fetchMock, BASE).length;
    stored = claimDetail({ status: 'APPROVED', version: 1, allowedTransitions: ['SETTLED', 'IN_REVIEW'] });
    release(jsonResponse(stored));

    expect(await within(actions()).findByText('Claim approved.')).toBeInTheDocument();
    expect(within(actions()).queryByRole('form')).not.toBeInTheDocument();
    await waitFor(() => expect(requestedUrls(fetchMock, BASE).length).toBeGreaterThan(loadsBefore));
    expect(within(actions()).getByRole('button', { name: 'Settle' })).toBeInTheDocument();
  });

  it('on 409 keeps the typed text, does not resubmit, and lets the user submit again after loading the latest version', async () => {
    const user = userEvent.setup();
    let stored = claimDetail();
    let posts = 0;
    const fetchMock = detailApi({
      claim: () => stored,
      extra: {
        [`POST ${BASE}/status-transitions`]: () => {
          posts += 1;
          return posts === 1
            ? jsonResponse({ title: 'Claim was changed by someone else', status: 409, code: 'STALE_VERSION',
                detail: 'Refresh to see the latest version, then try again.' }, 409)
            : jsonResponse(claimDetail({ status: 'REJECTED', version: 2, allowedTransitions: ['IN_REVIEW'] }));
        },
      },
    });
    renderClaim();
    await user.click(await actionButton('Reject'));
    const form = within(actions()).getByRole('form', { name: 'Reject' });
    await user.type(within(form).getByLabelText('Reason'), 'Damage predates the policy');

    // Someone else saves first.
    stored = claimDetail({ version: 1, estimatedTotalCost: 45000 });
    await user.click(within(form).getByRole('button', { name: 'Reject claim' }));

    const alert = await within(form).findByRole('alert');
    expect(alert).toHaveTextContent('Someone else changed this claim.');
    expect(within(form).getByLabelText('Reason')).toHaveValue('Damage predates the policy');
    expect(within(form).getByRole('button', { name: 'Reject claim' })).toBeDisabled();

    await user.click(within(alert).getByRole('button', { name: 'Load latest version' }));
    await waitFor(() => expect(within(form).queryByRole('alert')).not.toBeInTheDocument());

    // Loading the latest version does not send anything.
    expect(sentBodies(fetchMock, 'POST', `${BASE}/status-transitions`)).toHaveLength(1);
    expect(within(form).getByLabelText('Reason')).toHaveValue('Damage predates the policy');
    expect(screen.getByRole('region', { name: 'Claim facts' })).toHaveTextContent(/GBP\s45,000\.00/);

    await user.click(within(form).getByRole('button', { name: 'Reject claim' }));
    await within(actions()).findByText('Claim rejected.');
    expect(sentBodies(fetchMock, 'POST', `${BASE}/status-transitions`)).toEqual([
      { toStatus: 'REJECTED', reason: 'Damage predates the policy', version: 0 },
      { toStatus: 'REJECTED', reason: 'Damage predates the policy', version: 1 },
    ]);
  });

  it('does not let a background refresh change the version of an open form', async () => {
    const user = userEvent.setup();
    let stored = claimDetail();
    const fetchMock = detailApi({ claim: () => stored });
    const { queryClient } = renderClaim();
    await user.click(await actionButton('Change estimate'));
    const form = within(actions()).getByRole('form', { name: 'Change estimate' });
    await user.type(within(form).getByLabelText('New estimated total cost'), '43000');

    stored = claimDetail({ version: 3 });
    await queryClient.invalidateQueries({ queryKey: ['claims', 'detail', 5] });

    expect(await within(form).findByRole('alert')).toHaveTextContent(
      'Someone else changed this claim while this form was open.');
    expect(within(form).getByRole('button', { name: 'Save estimate' })).toBeDisabled();
    expect(within(form).getByLabelText('New estimated total cost')).toHaveValue('43000');
    expect(sentBodies(fetchMock, 'PATCH', `${BASE}/estimate`)).toHaveLength(0);
  });

  it('checks money is a valid amount before sending', async () => {
    const user = userEvent.setup();
    const fetchMock = detailApi({ claim: () => claimDetail({ status: 'APPROVED', allowedTransitions: ['SETTLED', 'IN_REVIEW'] }) });
    renderClaim();
    await user.click(await actionButton('Settle'));
    const form = within(actions()).getByRole('form', { name: 'Settle' });
    await user.type(within(form).getByLabelText('Total paid to date'), '12.345');
    await user.click(within(form).getByRole('button', { name: 'Settle claim' }));

    expect(within(form).getByRole('alert')).toHaveTextContent('enter an amount such as 5200 or 5200.50');
    expect(sentBodies(fetchMock, 'POST', `${BASE}/status-transitions`)).toHaveLength(0);
  });
});

describe('Claim detail: documents', () => {
  it('puts the Upload button on the same row as the file picker, with the hint below', async () => {
    detailApi();
    renderClaim();
    const input = await screen.findByLabelText('Add a document');
    const button = screen.getByRole('button', { name: 'Upload' });

    expect(button.parentElement).toBe(input.parentElement);
    expect(input.parentElement).toHaveClass('upload-row');
    const hint = screen.getByText('PDF, JPG or PNG, up to 10 MB.');
    expect(input.parentElement!.nextElementSibling).toBe(hint);
    expect(input).toHaveAccessibleDescription('PDF, JPG or PNG, up to 10 MB.');
  });

  it('refuses a file over 10 MB before sending it', async () => {
    const user = userEvent.setup();
    const fetchMock = detailApi();
    renderClaim();
    const input = await screen.findByLabelText('Add a document');
    const big = new File([new Uint8Array(10 * 1024 * 1024 + 1)], 'big.pdf', { type: 'application/pdf' });
    await user.upload(input, big);
    await user.click(screen.getByRole('button', { name: 'Upload' }));

    expect(screen.getByRole('alert')).toHaveTextContent('big.pdf is larger than the 10 MB limit.');
    expect(sentBodies(fetchMock, 'POST', `${BASE}/documents`)).toHaveLength(0);
  });

  it('shows the server message for a file of the wrong type', async () => {
    const user = userEvent.setup();
    detailApi({
      extra: {
        [`POST ${BASE}/documents`]: () => jsonResponse({
          title: 'Unsupported file type', status: 415, code: 'UNSUPPORTED_FILE_TYPE',
          detail: "Only PDF, JPG and PNG files are accepted. The file's content is not one of these.",
        }, 415),
      },
    });
    renderClaim();
    await user.upload(await screen.findByLabelText('Add a document'),
      new File(['not a pdf'], 'fake.pdf', { type: 'application/pdf' }));
    await user.click(screen.getByRole('button', { name: 'Upload' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Only PDF, JPG and PNG files are accepted.');
  });
});

describe('Claim detail: messages', () => {
  it('reuses the clientRequestId when the same message is sent again after an error', async () => {
    const user = userEvent.setup();
    let posts = 0;
    const fetchMock = detailApi({
      extra: {
        [`POST ${BASE}/messages`]: () => {
          posts += 1;
          return posts === 1
            ? jsonResponse({ title: 'Error', status: 503, detail: 'Service unavailable.' }, 503)
            : jsonResponse(message({ status: 'PENDING', sentAt: undefined }), 202);
        },
      },
    });
    renderClaim();
    await user.type(await screen.findByLabelText('Repairer'), 'City Motors');
    await user.type(screen.getByLabelText('Message'), 'Please send photos');
    await user.click(screen.getByRole('button', { name: 'Send message' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Service unavailable.');
    expect(screen.getByLabelText('Message')).toHaveValue('Please send photos');

    await user.click(screen.getByRole('button', { name: 'Send message' }));
    await screen.findByText('Message to City Motors queued.');

    const bodies = sentBodies(fetchMock, 'POST', `${BASE}/messages`) as { clientRequestId: string }[];
    expect(bodies).toHaveLength(2);
    expect(bodies[0].clientRequestId).toBeTruthy();
    expect(bodies[1].clientRequestId).toBe(bodies[0].clientRequestId);
  });

  it('uses a new clientRequestId when the message is changed after an error', async () => {
    const user = userEvent.setup();
    const fetchMock = detailApi({
      extra: { [`POST ${BASE}/messages`]: () => jsonResponse({ title: 'Error', status: 503 }, 503) },
    });
    renderClaim();
    await user.type(await screen.findByLabelText('Repairer'), 'City Motors');
    await user.type(screen.getByLabelText('Message'), 'Please send photos');
    await user.click(screen.getByRole('button', { name: 'Send message' }));
    await screen.findByRole('alert');

    await user.type(screen.getByLabelText('Message'), ' today');
    await user.click(screen.getByRole('button', { name: 'Send message' }));
    await waitFor(() => expect(sentBodies(fetchMock, 'POST', `${BASE}/messages`)).toHaveLength(2));

    const [first, second] = sentBodies(fetchMock, 'POST', `${BASE}/messages`) as { clientRequestId: string }[];
    expect(second.clientRequestId).not.toBe(first.clientRequestId);
  });

  it('shows each delivery status, and Retry only on a failed message', async () => {
    const user = userEvent.setup();
    const fetchMock = detailApi({
      messages: () => [
        message({ id: 2, repairerName: 'FAIL Garage', status: 'FAILED', attempts: 3, sentAt: undefined }),
        message({ id: 1, repairerName: 'City Motors', status: 'SENT' }),
      ],
      extra: {
        'POST /api/v1/messages/2/retry': () => jsonResponse(message({ id: 2, status: 'PENDING', attempts: 0 }), 202),
      },
    });
    renderClaim();

    const failed = (await screen.findByText('FAIL Garage')).closest('li')!;
    const sent = screen.getByText('City Motors').closest('li')!;
    expect(failed).toHaveTextContent('Failed');
    expect(sent).toHaveTextContent('Sent');
    expect(within(sent).queryByRole('button')).not.toBeInTheDocument();

    await user.click(within(failed).getByRole('button', { name: 'Retry message to FAIL Garage' }));
    await waitFor(() => expect(sentBodies(fetchMock, 'POST', '/api/v1/messages/2/retry')).toHaveLength(1));
  });

  it('checks again while a message is pending', async () => {
    let calls = 0;
    const fetchMock = detailApi({
      messages: () => {
        calls += 1;
        return [message({ status: calls === 1 ? 'PENDING' : 'SENT', sentAt: calls === 1 ? undefined : '2026-12-17T05:31:32Z' })];
      },
    });
    renderClaim();

    expect(await screen.findByText('Pending')).toBeInTheDocument();
    expect(screen.getByText('Checking delivery…')).toBeInTheDocument();
    expect(await screen.findByText('Sent', { selector: '.message-status' }, { timeout: 5000 })).toBeInTheDocument();
    expect(requestedUrls(fetchMock, `${BASE}/messages`).length).toBeGreaterThanOrEqual(2);
  }, 10_000);
});
