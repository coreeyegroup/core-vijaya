import { Alert, Button, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { FormDialog } from '../../components/FormDialog';
import { ProblemAlert } from '../../components/ProblemAlert';
import { ReasonDialog } from './dialogs';
import { medicineWarnings } from './medicineWarnings';

const READ = ['eye.clinical.read', 'pharmacy.dispense', 'eye.optometry.record', 'eye.consultation.record', 'eye.surgery.prepare'];
const WRITE = ['eye.optometry.record', 'eye.consultation.record', 'eye.surgery.prepare'];

export function useAllergies(patientId?: string) {
  const session = useSession();
  return useQuery({ queryKey: ['allergies', patientId], queryFn: () => api.patientAllergies(patientId!), enabled: !!patientId && READ.some(session.hasAnywhere) });
}

/** Allergies and conditions that matter for medicines: seen at every branch, asked once, corrected with a reason. */
export function AllergyBar({ patientId }: { patientId: string }) {
  const session = useSession();
  const q = useAllergies(patientId);
  const [adding, setAdding] = useState(false);
  const [ending, setEnding] = useState<api.AllergyView | undefined>();
  const write = WRITE.some(session.hasAnywhere);
  const none = useAction(() => api.noteAllergy(patientId, { kind: 'NONE_KNOWN' }), { invalidate: [['allergies']], success: 'Saved: no known allergy' });
  if (q.error) {
    return <ProblemAlert error={q.error} />;
  }
  if (!q.data) {
    return null;
  }
  const real = q.data.filter((a) => a.kind !== 'NONE_KNOWN');
  const asked = q.data.length > 0;
  return (
    <>
      <Alert severity={real.length ? 'error' : asked ? 'success' : 'warning'} sx={{ mb: 2 }} role="region" aria-label="Allergies"
        action={write && (
          <Stack direction="row">
            {!asked && <Button color="inherit" size="small" onClick={() => none.mutate(undefined)}>No allergy</Button>}
            <Button color="inherit" size="small" onClick={() => setAdding(true)}>Add…</Button>
          </Stack>
        )}>
        {!asked && 'Allergies: not asked yet.'}
        {asked && !real.length && 'No known allergy.'}
        {real.map((a) => (
          <Typography key={a.id} variant="body2" component="div">
            <strong>{a.kind === 'ALLERGY' ? 'Allergy' : 'Condition'}: {a.name}</strong>{a.reaction ? ` (${a.reaction})` : ''}
            {write && <Button color="inherit" size="small" sx={{ ml: 1, py: 0 }} onClick={() => setEnding(a)}>Remove…</Button>}
          </Typography>
        ))}
        <ProblemAlert error={none.error} />
      </Alert>
      {adding && <AddAllergy patientId={patientId} onClose={() => setAdding(false)} />}
      {ending && <EndAllergy patientId={patientId} allergy={ending} onClose={() => setEnding(undefined)} />}
    </>
  );
}

function EndAllergy({ patientId, allergy, onClose }: { patientId: string; allergy: api.AllergyView; onClose: () => void }) {
  const client = useAction((reason: string) => api.endAllergy(patientId, allergy.id!, { reason }), { invalidate: [['allergies']] });
  return <ReasonDialog title={`Remove ${allergy.name}`} label="Why is this not right?" submitLabel="Remove" success="Removed; the history keeps it" onClose={onClose} run={(reason) => client.mutateAsync(reason)} />;
}

function AddAllergy({ patientId, onClose }: { patientId: string; onClose: () => void }) {
  const [kind, setKind] = useState('ALLERGY');
  const [name, setName] = useState('');
  const [reaction, setReaction] = useState('');
  const save = useAction(() => api.noteAllergy(patientId, { kind, name, reaction: reaction || undefined }), { invalidate: [['allergies']], success: 'Saved', onDone: onClose });
  return (
    <FormDialog open title="Allergy or condition" submitLabel="Save" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error}>
      <TextField select label="What is it?" value={kind} onChange={(e) => setKind(e.target.value)}>
        <MenuItem value="ALLERGY">Allergy</MenuItem>
        <MenuItem value="CONDITION">Condition that matters for medicines</MenuItem>
      </TextField>
      <TextField label={kind === 'ALLERGY' ? 'Allergic to' : 'Condition'} value={name} onChange={(e) => setName(e.target.value)} required autoFocus
        helperText={kind === 'ALLERGY' ? 'Use the generic name, for example Sulfa or Penicillin' : 'For example Asthma'} />
      {kind === 'ALLERGY' && <TextField label="What happens?" value={reaction} onChange={(e) => setReaction(e.target.value)} placeholder="Rash, swelling…" />}
    </FormDialog>
  );
}

/** Under a list of medicines. Warns, never blocks: the doctor decides. */
export function MedicineWarnings({ patientId, medicines }: { patientId?: string; medicines: Array<{ name: string; eye?: string }> }) {
  const known = useAllergies(patientId).data ?? [];
  const warnings = medicineWarnings(medicines, known);
  return (
    <>
      {warnings.length > 0 && (
        <Alert severity="error" role="alert">
          {warnings.map((w) => <div key={w}>{w}</div>)}
          <div>Check before you go on. The doctor decides.</div>
        </Alert>
      )}
      {medicines.some((m) => m.name.trim()) && (
        <Typography variant="caption" color="text.secondary">Only common generic names are checked. Brand names and effects between medicines are not.</Typography>
      )}
    </>
  );
}
