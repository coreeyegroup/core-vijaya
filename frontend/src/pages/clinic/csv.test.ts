import { expect, it } from 'vitest';

import { toCsv } from './csv';

it('quotes commas and keeps Excel from running text as a formula', () => {
  expect(toCsv([['Vijaya, Main', 1200.5, -200], ['=1+1', 'say "hi"', '']])).toBe('\uFEFF"Vijaya, Main",1200.5,-200\r\n\'=1+1,"say ""hi""",\r\n');
});
