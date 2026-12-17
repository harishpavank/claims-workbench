import { describe, expect, it } from 'vitest';
import { marketLabel } from './format';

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
