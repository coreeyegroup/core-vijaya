import { describe, expect, it } from 'vitest';

import { visibleItems } from './navigation';

describe('navigation', () => {
  it('shows only items whose permission is held somewhere', () => {
    const held = new Set(['org.centre.read']);
    const labels = visibleItems((p) => held.has(p)).map((i) => i.label);
    expect(labels).toEqual(['Overview', 'Centres', 'Opening and problems', 'Training', 'Help centre', 'Access guide']);
  });

  it('shows approvals for either approval permission', () => {
    const labels = visibleItems((p) => p === 'iam.role.approve').map((i) => i.label);
    expect(labels).toContain('Approvals');
  });

  it('keeps the daily screens in front and the set-up screens under More', () => {
    const main = visibleItems(() => true).filter((i) => !i.advanced).map((i) => i.to);
    expect(main).toEqual(expect.arrayContaining(['/reception', '/staff-access', '/centres', '/audit', '/help']));
    expect(main).not.toContain('/roles');
  });
});
