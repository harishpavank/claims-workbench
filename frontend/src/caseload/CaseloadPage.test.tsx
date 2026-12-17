import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { claim, page, summary } from '../test/fixtures';
import { jsonResponse, mockApi, renderAt, requestedUrls } from '../test/render';
import { CaseloadPage } from './CaseloadPage';

function okApi(claimsPage = page([claim()])) {
  return mockApi({
    '/api/v1/claims': () => jsonResponse(claimsPage),
    '/api/v1/claims/summary': () => jsonResponse(summary),
  });
}

const location = () => screen.getByTestId('location').textContent;

describe('Caseload filters in the URL', () => {
  it('reads the filters from the URL and sends them to the API', async () => {
    const fetchMock = okApi(page([claim()], { page: 1, totalElements: 25, totalPages: 2 }));
    renderAt(<CaseloadPage />, '/?status=IN_REVIEW&lineOfBusiness=MOTOR&market=gb&q=smith&page=2');

    expect(screen.getByLabelText('Status')).toHaveValue('IN_REVIEW');
    expect(screen.getByLabelText('Line of business')).toHaveValue('MOTOR');
    expect(screen.getByLabelText('Market')).toHaveValue('GB');
    expect(screen.getByLabelText('Search')).toHaveValue('smith');

    await screen.findByRole('link', { name: 'CLM-100001' });
    const [url] = requestedUrls(fetchMock, '/api/v1/claims');
    expect(Object.fromEntries(url.searchParams)).toEqual({
      status: 'IN_REVIEW', lineOfBusiness: 'MOTOR', market: 'GB', q: 'smith', page: '1', size: '20',
    });
  });

  it('ignores unknown values in the URL', async () => {
    const fetchMock = okApi();
    renderAt(<CaseloadPage />, '/?status=LOST&lineOfBusiness=BOATS&page=-3');

    await screen.findByRole('link', { name: 'CLM-100001' });
    expect(screen.getByLabelText('Status')).toHaveValue('');
    const [url] = requestedUrls(fetchMock, '/api/v1/claims');
    expect(Object.fromEntries(url.searchParams)).toEqual({ page: '0', size: '20' });
  });

  it('writes a list filter to the URL at once and goes back to the first page', async () => {
    const user = userEvent.setup();
    const fetchMock = okApi(page([claim()], { totalElements: 45, totalPages: 3, page: 1 }));
    renderAt(<CaseloadPage />, '/?market=GB&page=2');
    await screen.findByRole('link', { name: 'CLM-100001' });

    await user.selectOptions(screen.getByLabelText('Line of business'), 'Property');

    expect(location()).toBe('/?lineOfBusiness=PROPERTY&market=GB');
    await waitFor(() => {
      const last = requestedUrls(fetchMock, '/api/v1/claims').at(-1)!;
      expect(last.searchParams.get('lineOfBusiness')).toBe('PROPERTY');
      expect(last.searchParams.get('page')).toBe('0');
    });
  });

  it('writes search to the URL on Enter, not on every key', async () => {
    const user = userEvent.setup();
    okApi();
    renderAt(<CaseloadPage />, '/');
    await screen.findByRole('link', { name: 'CLM-100001' });

    await user.type(screen.getByLabelText('Search'), 'Byrne');
    expect(location()).toBe('/');

    await user.keyboard('{Enter}');
    expect(location()).toBe('/?q=Byrne');
  });

  it('offers the markets from the summary, by name and code, and applies one at once', async () => {
    const user = userEvent.setup();
    const fetchMock = okApi();
    renderAt(<CaseloadPage />, '/');
    await screen.findByRole('option', { name: 'Ireland (IE)' });

    const options = within(screen.getByLabelText('Market')).getAllByRole('option').map((o) => o.textContent);
    expect(options).toEqual(['All markets', 'Australia (AU)', 'Germany (DE)', 'France (FR)',
      'United Kingdom (GB)', 'Ireland (IE)', 'India (IN)']);

    await user.selectOptions(screen.getByLabelText('Market'), 'Ireland (IE)');
    expect(location()).toBe('/?market=IE');
    await waitFor(() => {
      expect(requestedUrls(fetchMock, '/api/v1/claims').at(-1)!.searchParams.get('market')).toBe('IE');
    });
  });

  it('ignores an unknown market in the URL and never sends it', async () => {
    const fetchMock = okApi();
    renderAt(<CaseloadPage />, '/?market=ZZ&status=NEW');

    await screen.findByRole('link', { name: 'CLM-100001' });
    expect(screen.getByLabelText('Market')).toHaveValue('');
    expect(screen.queryByRole('option', { name: /ZZ/ })).not.toBeInTheDocument();
    const urls = requestedUrls(fetchMock, '/api/v1/claims');
    expect(urls.length).toBeGreaterThan(0);
    expect(urls.every((url) => !url.searchParams.has('market'))).toBe(true);
    expect(urls[0].searchParams.get('status')).toBe('NEW');
  });

  it('uses a market from the URL as it is if the market list cannot be loaded', async () => {
    const fetchMock = mockApi({
      '/api/v1/claims': () => jsonResponse(page([claim()])),
      '/api/v1/claims/summary': () => jsonResponse({ title: 'Error', status: 500 }, 500),
    });
    renderAt(<CaseloadPage />, '/?market=GB');

    await screen.findByRole('link', { name: 'CLM-100001' });
    expect(screen.getByLabelText('Market')).toHaveValue('GB');
    expect(requestedUrls(fetchMock, '/api/v1/claims')[0].searchParams.get('market')).toBe('GB');
  });

  it('clears every filter', async () => {
    const user = userEvent.setup();
    okApi();
    renderAt(<CaseloadPage />, '/?status=NEW&q=smith');
    await screen.findByRole('link', { name: 'CLM-100001' });

    await user.click(screen.getByRole('button', { name: 'Clear filters' }));

    expect(location()).toBe('/');
    expect(screen.getByLabelText('Status')).toHaveValue('');
    expect(screen.getByLabelText('Search')).toHaveValue('');
  });

  it('keeps filters when paging', async () => {
    const user = userEvent.setup();
    okApi(page([claim()], { totalElements: 45, totalPages: 3 }));
    renderAt(<CaseloadPage />, '/?status=NEW');
    await screen.findByText('Showing 1–20 of 45');

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(location()).toBe('/?status=NEW&page=2');
  });
});

describe('Caseload states', () => {
  it('shows a loading state, then the table', async () => {
    okApi();
    renderAt(<CaseloadPage />);
    expect(screen.getByText('Loading claims…')).toBeInTheDocument();
    expect(await screen.findByRole('link', { name: 'CLM-100001' })).toBeInTheDocument();
  });

  it('shows an empty state with a way out when filters match nothing', async () => {
    const user = userEvent.setup();
    okApi(page([]));
    renderAt(<CaseloadPage />, '/?q=nobody');

    expect(await screen.findByText('No claims match these filters.')).toBeInTheDocument();
    await user.click(within(screen.getByRole('region', { name: 'Claims' }))
      .getByRole('button', { name: 'Clear filters' }));
    expect(location()).toBe('/');
  });

  it('shows the error with a Retry button, and recovers when Retry works', async () => {
    const user = userEvent.setup();
    let fail = true;
    mockApi({
      '/api/v1/claims': () => fail
        ? jsonResponse({ title: 'Internal Server Error', status: 500, detail: 'Database unavailable.' }, 500)
        : jsonResponse(page([claim()])),
      '/api/v1/claims/summary': () => jsonResponse(summary),
    });
    renderAt(<CaseloadPage />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Could not load claims.');
    expect(alert).toHaveTextContent('Database unavailable.');
    expect(screen.queryByRole('table')).not.toBeInTheDocument();

    fail = false;
    await user.click(within(alert).getByRole('button', { name: 'Retry' }));

    expect(await screen.findByRole('link', { name: 'CLM-100001' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows the summary error on its own, leaving the table usable', async () => {
    mockApi({
      '/api/v1/claims': () => jsonResponse(page([claim()])),
      '/api/v1/claims/summary': () => Promise.reject(new TypeError('Failed to fetch')),
    });
    renderAt(<CaseloadPage />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not load the summary.');
    expect(await screen.findByRole('link', { name: 'CLM-100001' })).toBeInTheDocument();
  });
});

describe('Caseload summary', () => {
  it('shows overdue, counts by status and exposure per currency, never added together', async () => {
    okApi();
    renderAt(<CaseloadPage />);

    const region = await screen.findByRole('region', { name: 'Summary' });
    await within(region).findByText('Overdue');
    expect(region).toHaveTextContent('5Overdue');
    expect(within(region).getByText('In review').nextSibling).toHaveTextContent('5');

    const amounts = within(region).getAllByRole('listitem').map((li) => li.textContent);
    expect(amounts).toHaveLength(2);
    expect(amounts[0]).toMatch(/EUR\s152,300\.00/);
    expect(amounts[1]).toMatch(/GBP\s51,600\.00/);
    expect(region).not.toHaveTextContent(/203,900/);
    expect(region).toHaveTextContent('Shown per currency');
  });
});
