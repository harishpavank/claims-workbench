import { screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { claim } from '../test/fixtures';
import { renderAt } from '../test/render';
import stylesheet from '../index.css?raw';
import { ClaimsTable } from './ClaimsTable';

/** Loads the real stylesheet so the cascade, including specificity, is what a browser would apply. */
let style: HTMLStyleElement;
beforeEach(() => {
  style = document.createElement('style');
  style.textContent = stylesheet;
  document.head.append(style);
});
afterEach(() => style.remove());

describe('Claims table alignment', () => {
  it('right-aligns the outstanding exposure cells, like their heading', () => {
    renderAt(<ClaimsTable claims={[claim()]} caseloadSearch="" />);

    const heading = screen.getByRole('columnheader', { name: 'Outstanding exposure' });
    const cell = within(screen.getAllByRole('row')[1]).getAllByRole('cell').at(-1)!;
    expect(getComputedStyle(heading).textAlign).toBe('right');
    expect(getComputedStyle(cell).textAlign).toBe('right');
    expect(getComputedStyle(cell).fontVariantNumeric).toBe('tabular-nums');
  });

  it('keeps the other columns left-aligned', () => {
    renderAt(<ClaimsTable claims={[claim()]} caseloadSearch="" />);
    const cell = screen.getByText('Oliver Bennett');
    expect(getComputedStyle(cell).textAlign).toBe('left');
  });
});
