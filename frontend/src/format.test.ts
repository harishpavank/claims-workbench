import { describe, expect, it } from 'vitest';
import { eventDetailText, marketLabel } from './format';

describe('marketLabel', () => {
  it('shows the region name with its code', () => {
    expect(marketLabel('IE')).toBe('Ireland (IE)');
    expect(marketLabel('IN')).toBe('India (IN)');
  });

  it('falls back to the code when it is not a known region', () => {
    expect(marketLabel('XY')).toBe('XY');
    expect(marketLabel('NOT-A-CODE')).toBe('NOT-A-CODE');
  });
});

describe('eventDetailText', () => {
  it('shows status codes as labels in status events', () => {
    expect(eventDetailText('STATUS_CHANGED', 'From IN_REVIEW to AWAITING_INFO; reason: Need photos'))
      .toBe('From In review to Awaiting info; reason: Need photos');
    expect(eventDetailText('STATUS_CHANGED', 'Status changed to IN_REVIEW')).toBe('Status changed to In review');
    expect(eventDetailText('CLAIM_REOPENED', 'Reopened from SETTLED; reason: Hidden damage; authorised by: Claims Manager'))
      .toBe('Reopened from Settled; reason: Hidden damage; authorised by: Claims Manager');
  });

  it('leaves typed text as written', () => {
    expect(eventDetailText('STATUS_CHANGED', 'From IN_REVIEW to REJECTED; reason: NEW damage, not APPROVED repairs'))
      .toBe('From In review to Rejected; reason: NEW damage, not APPROVED repairs');
    expect(eventDetailText('DOCUMENT_ADDED', 'File: NEW_SETTLED.pdf')).toBe('File: NEW_SETTLED.pdf');
  });
});
