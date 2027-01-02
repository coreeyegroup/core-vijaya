import { describe, expect, it } from 'vitest';

import { medicineWarnings } from './medicineWarnings';

const allergy = (name: string) => [{ kind: 'ALLERGY', name }];

describe('medicineWarnings', () => {
  it('finds the same medicine and its group', () => {
    expect(medicineWarnings([{ name: 'Moxifloxacin 0.5% eye drops' }], allergy('Moxifloxacin'))).toHaveLength(1);
    expect(medicineWarnings([{ name: 'Dorzolamide 2% eye drops' }], allergy('Sulfa drugs'))[0]).toContain('sulfa');
    expect(medicineWarnings([{ name: 'Cefixime 200 mg tablet' }], allergy('Penicillin'))[0]).toContain('related to penicillin');
    expect(medicineWarnings([{ name: 'Ofloxacin 0.3% eye drops' }], allergy('ciprofloxacin'))).toHaveLength(1);
  });
  it('knows conditions', () => {
    expect(medicineWarnings([{ name: 'Timolol 0.5% eye drops' }], [{ kind: 'CONDITION', name: 'Asthma since childhood' }])).toHaveLength(1);
    expect(medicineWarnings([{ name: 'Timolol 0.5% eye drops' }], allergy('dust'))).toEqual([]);
  });
  it('does not warn for common words or nothing known', () => {
    expect(medicineWarnings([{ name: 'Latanoprost eye drops' }], allergy('some eye drops'))).toEqual([]);
    expect(medicineWarnings([{ name: 'Timolol' }], [{ kind: 'NONE_KNOWN', name: 'No known allergy' }])).toEqual([]);
  });
  it('sees a medicine twice, but not one line for each eye', () => {
    const timolol = (eye: string) => ({ name: 'Timolol 0.5% eye drops', eye });
    expect(medicineWarnings([timolol('Right eye'), timolol('Left eye')], [])).toEqual([]);
    expect(medicineWarnings([timolol('Right eye'), timolol('Both eyes')], [])).toHaveLength(1);
  });
});
