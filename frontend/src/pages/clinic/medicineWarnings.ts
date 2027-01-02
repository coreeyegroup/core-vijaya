/**
 * A help for the doctor, never complete (ADR-0025): compares generic names with what is written about the patient.
 * It knows no brand names and no interactions between medicines. The doctor decides. The clinic's doctor must read and
 * approve these lists before the clinic relies on them.
 */
interface Group {
  /** Words that mean this allergy or condition. */
  when: string[];
  medicines: string[];
  says: string;
}

const NSAID = ['ketorolac', 'nepafenac', 'bromfenac', 'flurbiprofen', 'diclofenac', 'aspirin', 'ibuprofen', 'naproxen', 'aceclofenac', 'indomethacin', 'indometacin'];
const PENICILLIN = ['penicillin', 'amoxicillin', 'amoxycillin', 'ampicillin', 'cloxacillin', 'flucloxacillin', 'piperacillin'];
const CEPHALOSPORIN = ['cefixime', 'cefuroxime', 'cefalexin', 'cephalexin', 'cefazolin', 'ceftazidime', 'ceftriaxone', 'cefpodoxime', 'cefadroxil'];
const SULFA = ['sulfacetamide', 'sulfamethoxazole', 'cotrimoxazole', 'sulfadiazine', 'acetazolamide', 'methazolamide', 'dorzolamide', 'brinzolamide'];
const QUINOLONE = ['moxifloxacin', 'ofloxacin', 'levofloxacin', 'ciprofloxacin', 'gatifloxacin', 'besifloxacin', 'norfloxacin'];
const AMINOGLYCOSIDE = ['tobramycin', 'gentamicin', 'neomycin', 'framycetin', 'amikacin'];
const BETA_BLOCKER = ['timolol', 'betaxolol', 'levobunolol', 'carteolol'];

const ALLERGIES: Group[] = [
  { when: ['penicillin', ...PENICILLIN], medicines: PENICILLIN, says: 'is a penicillin' },
  { when: ['penicillin', ...PENICILLIN], medicines: CEPHALOSPORIN, says: 'is related to penicillin' },
  { when: ['cephalosporin', ...CEPHALOSPORIN], medicines: CEPHALOSPORIN, says: 'is a cephalosporin' },
  { when: ['sulfa', 'sulpha', 'sulfonamide', 'sulphonamide', ...SULFA], medicines: SULFA, says: 'is related to sulfa medicines' },
  { when: ['nsaid', 'pain killer', 'painkiller', ...NSAID], medicines: NSAID, says: 'belongs to the same pain medicines (NSAID)' },
  { when: ['quinolone', ...QUINOLONE], medicines: QUINOLONE, says: 'is a quinolone' },
  { when: ['aminoglycoside', ...AMINOGLYCOSIDE], medicines: AMINOGLYCOSIDE, says: 'is an aminoglycoside' },
];

const CONDITIONS: Group[] = [
  { when: ['asthma', 'copd', 'wheez', 'heart block', 'bradycardia', 'slow pulse', 'slow heart'], medicines: BETA_BLOCKER, says: 'is a beta-blocker' },
  { when: ['asthma'], medicines: NSAID, says: 'is an NSAID, which can start asthma in some patients' },
];

export interface KnownAllergy {
  kind?: string;
  name?: string;
}

const first = (name: string) => name.trim().toLowerCase().split(/[\s,(]+/)[0] ?? '';

/** Plain sentences for the doctor; an empty list does not mean that the medicines are safe. */
export function medicineWarnings(medicines: Array<{ name: string; eye?: string }>, known: KnownAllergy[]): string[] {
  const out = new Set<string>();
  const list = medicines.filter((m) => m.name.trim());
  for (const m of list) {
    const name = m.name.toLowerCase();
    for (const k of known) {
      const text = (k.name ?? '').toLowerCase();
      if (k.kind === 'ALLERGY') {
        const same = text.split(/[^a-z]+/).some((w) => w.length >= 5 && !['drops', 'tablet', 'allergy', 'ointment'].includes(w) && name.includes(w));
        if (same) {
          out.add(`${m.name}: the patient is allergic to ${k.name}.`);
          continue;
        }
      }
      for (const g of k.kind === 'ALLERGY' ? ALLERGIES : k.kind === 'CONDITION' ? CONDITIONS : []) {
        if (g.when.some((w) => text.includes(w)) && g.medicines.some((x) => name.includes(x))) {
          out.add(`${m.name} ${g.says}. The patient has: ${k.name}.`);
        }
      }
    }
  }
  const bothEyes = (e?: string) => !e || e === 'Both eyes' || e === 'BE';
  list.forEach((m, i) => list.slice(i + 1).forEach((n) => {
    if (first(m.name).length > 3 && first(m.name) === first(n.name) && (m.eye === n.eye || bothEyes(m.eye) || bothEyes(n.eye))) {
      out.add(`${first(m.name)} is in the list twice.`);
    }
  }));
  return [...out];
}
