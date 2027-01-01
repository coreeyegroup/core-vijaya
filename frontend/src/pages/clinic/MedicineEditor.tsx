import { Autocomplete, Box, Button, IconButton, MenuItem, Stack, TextField, Typography } from '@mui/material';

/** One medicine. Stored as one line of text: name | dose | eye | how often | how long. */
export interface Medicine {
  name: string;
  dose: string;
  eye: string;
  frequency: string;
  duration: string;
}

const EMPTY: Medicine = { name: '', dose: '', eye: '', frequency: '', duration: '' };
const EYES = ['Right eye', 'Left eye', 'Both eyes', 'By mouth'];
const DOSES = ['1 drop', 'Thin line', '1 tablet', '5 ml'];
const FREQUENCIES = ['once a day', 'twice a day', 'three times a day', 'four times a day', 'every 2 hours', 'every hour', 'at bedtime', 'when needed'];
const DURATIONS = ['3 days', '5 days', '7 days', '10 days', '2 weeks', '1 month', '3 months', 'continue'];
/** Generic names used often in eye clinics; any other name can be typed. */
const NAMES = [
  'Carboxymethylcellulose 0.5% eye drops', 'Moxifloxacin 0.5% eye drops', 'Tobramycin 0.3% eye drops', 'Prednisolone acetate 1% eye drops',
  'Dexamethasone 0.1% eye drops', 'Fluorometholone 0.1% eye drops', 'Nepafenac 0.1% eye drops', 'Ketorolac 0.5% eye drops',
  'Olopatadine 0.1% eye drops', 'Timolol 0.5% eye drops', 'Latanoprost 0.005% eye drops', 'Brimonidine 0.2% eye drops',
  'Dorzolamide 2% eye drops', 'Homatropine 2% eye drops', 'Cyclopentolate 1% eye drops', 'Natamycin 5% eye drops',
  'Chloramphenicol 1% eye ointment', 'Acyclovir 3% eye ointment', 'Acetazolamide 250 mg tablet', 'Paracetamol 500 mg tablet',
];

/** Older notes were free text: such a line is kept whole as the name. */
export function parseMedicines(text?: string | null): Medicine[] {
  return (text ?? '').split('\n').filter((l) => l.trim()).map((l) => {
    const [name = '', dose = '', eye = '', frequency = '', duration = ''] = l.split('|').map((x) => x.trim());
    return { name, dose, eye, frequency, duration };
  });
}

export function formatMedicines(list: Medicine[]): string {
  const clean = (s: string) => s.replace(/[|\n]/g, ' ').trim();
  return list.filter((m) => m.name.trim()).map((m) => {
    const rest = [m.dose, m.eye, m.frequency, m.duration].map(clean);
    return rest.some(Boolean) ? [clean(m.name), ...rest].join(' | ') : clean(m.name);
  }).join('\n');
}

/** A medicine row with details but no name would be lost on saving. */
export function medicineWithoutName(list: Medicine[]): boolean {
  return list.some((m) => !m.name.trim() && (m.dose || m.eye || m.frequency || m.duration));
}

export function MedicineEditor({ value, onChange, disabled }: { value: Medicine[]; onChange: (v: Medicine[]) => void; disabled?: boolean }) {
  const set = (i: number, patch: Partial<Medicine>) => onChange(value.map((m, j) => (j === i ? { ...m, ...patch } : m)));
  const pick = (i: number, k: 'name' | 'dose' | 'frequency' | 'duration', label: string, options: string[]) => (
    <Autocomplete freeSolo options={options} value={value[i]?.[k] ?? ''} disabled={disabled} onInputChange={(_, v) => set(i, { [k]: v })}
      renderInput={(p) => <TextField {...p} label={label} />} />
  );
  return (
    <Box role="group" aria-label="Medicines">
      <Typography variant="body2" sx={{ mb: 1, fontWeight: 600 }}>Medicines</Typography>
      {value.length === 0 && disabled && <Typography variant="body2" color="text.secondary">None</Typography>}
      <Stack spacing={1.5}>
        {value.map((m, i) => (
          <Stack key={i} direction="row" spacing={1} sx={{ alignItems: 'flex-start' }}>
            <Box sx={{ flexGrow: 1, display: 'grid', gap: 1, gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr', md: '1fr 1fr 1.4fr 1fr' } }}>
              <Box sx={{ gridColumn: '1 / -1' }}>{pick(i, 'name', `Medicine ${i + 1}`, NAMES)}</Box>
              {pick(i, 'dose', 'Dose', DOSES)}
              <TextField select label="Where" value={m.eye} disabled={disabled} onChange={(e) => set(i, { eye: e.target.value })}>
                <MenuItem value="">—</MenuItem>
                {[...new Set([...EYES, m.eye])].filter(Boolean).map((e) => <MenuItem key={e} value={e}>{e}</MenuItem>)}
              </TextField>
              {pick(i, 'frequency', 'How often', FREQUENCIES)}
              {pick(i, 'duration', 'How long', DURATIONS)}
            </Box>
            {!disabled && <IconButton aria-label={`Remove medicine ${i + 1}`} onClick={() => onChange(value.filter((_, j) => j !== i))}>×</IconButton>}
          </Stack>
        ))}
      </Stack>
      {!disabled && <Button sx={{ mt: 1 }} onClick={() => onChange([...value, EMPTY])}>Add a medicine</Button>}
    </Box>
  );
}
