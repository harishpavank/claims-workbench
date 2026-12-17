import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { claim } from '../test/fixtures';
import { renderAt } from '../test/render';
import { ClaimsTable } from './ClaimsTable';

const overdue = claim({ id: 10, claimNumber: 'CLM-100010', overdue: true, dueAt: '2026-12-11T10:00:00Z' });
const onTime = claim({ id: 6, claimNumber: 'CLM-100006', overdue: false });

function rowFor(claimNumber: string) {
  return screen.getByRole('link', { name: claimNumber }).closest('tr')!;
}

describe('ClaimsTable overdue marker', () => {
  it('marks an overdue claim with the text "Overdue", not only colour', () => {
    renderAt(<ClaimsTable claims={[overdue, onTime]} caseloadSearch="" />);

    expect(within(rowFor('CLM-100010')).getByText('Overdue')).toBeVisible();
    expect(rowFor('CLM-100010')).toHaveClass('is-overdue');
  });

  it('does not mark a claim that is not overdue', () => {
    renderAt(<ClaimsTable claims={[overdue, onTime]} caseloadSearch="" />);

    expect(within(rowFor('CLM-100006')).queryByText('Overdue')).not.toBeInTheDocument();
    expect(rowFor('CLM-100006')).not.toHaveClass('is-overdue');
    expect(screen.getAllByText('Overdue')).toHaveLength(1);
  });

  it('keeps the order it is given and shows exposure with its currency', () => {
    renderAt(<ClaimsTable claims={[overdue, onTime]} caseloadSearch="" />);

    const rows = screen.getAllByRole('row').slice(1);
    expect(within(rows[0]).getByRole('link')).toHaveTextContent('CLM-100010');
    expect(within(rows[1]).getByRole('link')).toHaveTextContent('CLM-100006');
    expect(rows[0]).toHaveTextContent(/GBP\s3,200\.00/);
  });

  it('shows a dash instead of the due date for closed claims, read out as "Closed"', () => {
    const settled = claim({ id: 18, claimNumber: 'CLM-100018', status: 'SETTLED', dueAt: '2026-11-16T10:00:00Z' });
    const rejected = claim({ id: 16, claimNumber: 'CLM-100016', status: 'REJECTED' });
    renderAt(<ClaimsTable claims={[settled, rejected, onTime]} caseloadSearch="" />);

    for (const claimNumber of ['CLM-100018', 'CLM-100016']) {
      const dueCell = within(rowFor(claimNumber)).getAllByRole('cell')[4];
      expect(dueCell).toHaveTextContent('—');
      expect(within(dueCell).getByText('Closed')).toHaveClass('visually-hidden');
      expect(within(dueCell).getByText('—')).toHaveAttribute('aria-hidden', 'true');
      expect(dueCell.querySelector('time')).toBeNull();
    }
    expect(within(rowFor('CLM-100006')).getAllByRole('cell')[4].querySelector('time')).not.toBeNull();
  });

  it('keeps the due cell a normal table cell and puts layout on an inner element', () => {
    renderAt(<ClaimsTable claims={[overdue]} caseloadSearch="" />);
    const dueCell = within(rowFor('CLM-100010')).getAllByRole('cell')[4];
    expect(dueCell).not.toHaveClass('due');
    expect(dueCell.firstElementChild).toHaveClass('due');
  });

  it('opens the claim from the keyboard and by clicking the row', async () => {
    const user = userEvent.setup();
    renderAt(<ClaimsTable claims={[overdue]} caseloadSearch="status=IN_REVIEW" />);

    await user.tab();
    expect(screen.getByRole('link', { name: 'CLM-100010' })).toHaveFocus();
    await user.keyboard('{Enter}');
    expect(screen.getByTestId('location')).toHaveTextContent('/claims/10');
  });

  it('opens the claim when any cell in the row is clicked', async () => {
    const user = userEvent.setup();
    renderAt(<ClaimsTable claims={[overdue]} caseloadSearch="" />);

    await user.click(screen.getByText('Oliver Bennett'));
    expect(screen.getByTestId('location')).toHaveTextContent('/claims/10');
  });
});
