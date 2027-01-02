import { describe, expect, it } from 'vitest';

import { findHeadings, parseCsv, toRows } from './sheet';

const columns = [
  { key: 'oldNumber', label: 'Old file number', aliases: ['file no', 'mrn'] }, { key: 'name', label: 'Full name', aliases: ['name', 'patient name'] },
  { key: 'mobile', label: 'Mobile', aliases: ['phone'] },
];

describe('lists from Excel', () => {
  it('reads quoted cells, and semicolons from a European Excel', () => {
    expect(parseCsv('a,b\r\n"x, y","say ""hi"""')).toEqual([['a', 'b'], ['x, y', 'say "hi"']]);
    expect(parseCsv('a;b;c\n1;2,5;3')[1]).toEqual(['1', '2,5', '3']);
  });

  it('finds the heading line below a title and keeps the line numbers of the file', () => {
    const cells = [['My clinic'], ['Name', 'MRN', 'Phone*'], ['Ravi', '45', '900'], ['', '', ''], ['Asha', '46', '']];
    const h = findHeadings(cells, columns);
    expect(h).toEqual({ line: 1, map: { name: 0, oldNumber: 1, mobile: 2 } });
    expect(toRows(cells, h.line, h.map)).toEqual([
      { line: 3, values: { name: 'Ravi', oldNumber: '45', mobile: '900' } }, { line: 5, values: { name: 'Asha', oldNumber: '46', mobile: '' } },
    ]);
  });
});
