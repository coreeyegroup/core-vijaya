import { Box, Paper, Typography } from '@mui/material';

import type * as api from '../../api/generated/core-vijaya';
import { Section } from '../../components/Section';
import { clock, dateLabel } from './common';

const SIDES: Record<string, string> = { re: 'right eye', le: 'left eye' };
const NAMES: Record<string, string> = {
  ucva: 'Unaided vision', pgva: 'Vision with present glasses', near: 'Near vision', sph: 'Sphere', cyl: 'Cylinder', axis: 'Axis', add: 'Near add', bcva: 'Best corrected vision',
  iop: 'Eye pressure', anterior_segment: 'Anterior segment', posterior_segment: 'Fundus', diagnosis_code: 'ICD-10', medications: 'Medicines', follow_up_days: 'Follow-up (days)',
  glasses_prescribed: 'Glasses prescribed', surgery_advised: 'Surgery advised', surgery_procedure: 'Procedure', surgery_eye: 'Operative eye',
};

function label(field = ''): string {
  const side = SIDES[field.slice(-2)];
  const base = side && field.at(-3) === '_' ? field.slice(0, -3) : field;
  const name = NAMES[base] ?? base.replaceAll('_', ' ').replace(/^./, (x) => x.toUpperCase());
  return side && base !== field ? `${name}, ${side}` : name;
}

const value = (v?: string) => (v === undefined || v === '' ? 'empty' : v === 'true' ? 'yes' : v === 'false' ? 'no' : v);

/** What was changed after the visit was completed: who, when, why, and the earlier values. */
export function Corrections({ list }: { list: api.CorrectionView[] }) {
  return (
    <Section title="Corrections" description="The sections above show the corrected values.">
      <Paper sx={{ p: 1.5 }}>
        {list.map((c) => (
          <Box key={c.id} sx={{ mb: 1.5 }}>
            <Typography variant="body2"><strong>{c.section === 'OPTOMETRY' ? 'Eye test' : 'Consultation'}</strong> · {dateLabel(c.correctedAt?.slice(0, 10))} {clock(c.correctedAt)} · {c.correctedByName} · “{c.reason}”</Typography>
            {(c.changes ?? []).map((x) => (
              <Typography key={x.field} variant="body2" sx={{ pl: 2, whiteSpace: 'pre-line' }}>{label(x.field)}: <s>{value(x.before)}</s> → {value(x.after)}</Typography>
            ))}
          </Box>
        ))}
      </Paper>
    </Section>
  );
}
