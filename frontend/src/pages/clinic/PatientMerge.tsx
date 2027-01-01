import { Alert, Box, Checkbox, FormControlLabel, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { FormDialog } from '../../components/FormDialog';
import { ageSex, dateLabel } from './common';
import { PatientPicker } from './dialogs';

const FIELDS: Array<[string, (p: api.PatientView) => string | undefined]> = [
  ['Patient no.', (p) => p.uhid], ['Name', (p) => p.fullName], ['Age / sex', (p) => ageSex(p.ageYears, p.sex)],
  ['Born', (p) => (p.birthDate ? `${dateLabel(p.birthDate)}${p.birthDateEstimated ? ' (estimated)' : ''}` : undefined)],
  ['Mobile', (p) => p.mobile], ['Address', (p) => [p.addressLine, p.city].filter(Boolean).join(', ')], ['Registered', (p) => `${dateLabel(p.createdAt?.slice(0, 10))}, ${p.registeredCentreName}`],
];

/** Joins another registration of the same person into the open one. There is no undo button, so both are shown side by side first. */
export function MergeDialog({ keep, onClose }: { keep: api.PatientView; onClose: () => void }) {
  const found = useQuery({ queryKey: ['patient', keep.id, 'duplicates'], queryFn: () => api.possibleDuplicates(keep.id!) });
  const [chosen, setChosen] = useState<api.PatientView | undefined>();
  const [reason, setReason] = useState('');
  const [sure, setSure] = useState(false);
  const [tried, setTried] = useState(false);
  const other = chosen ?? (found.data?.length === 1 ? found.data[0] : undefined);
  const action = useAction(() => api.mergePatient(keep.id!, {
    duplicateId: other!.id!, reason, confirmDifferences: sure, expectedVersion: keep.version ?? 0, duplicateVersion: other!.version ?? 0,
  }), { invalidate: [['patient'], ['patients'], ['visits'], ['bills'], ['appointments'], ['follow-ups']], success: `Records joined under ${keep.uhid}`, onDone: onClose });
  const same = other?.id === keep.id;
  return (
    <FormDialog open title={`Join a duplicate into ${keep.uhid}`} submitLabel="Join records" maxWidth="md" onClose={onClose} busy={action.isPending} error={action.error}
      onSubmit={() => { setTried(true); if (other && !same && sure) { action.mutate(undefined); } }}
      intro={<Typography variant="body2" color="text.secondary">All visits, bills and appointments of the other record move here. Its number then leads to this record.</Typography>}>
      <PatientPicker value={other} onChange={(p) => { setChosen(p); setSure(false); }} label="The other record of this patient" />
      {same && <Alert severity="warning">This is the same record. Choose the other one.</Alert>}
      {other && !same && (
        <Table size="small" aria-label="Both records">
          <TableHead><TableRow><TableCell /><TableCell>Stays</TableCell><TableCell>Is closed</TableCell></TableRow></TableHead>
          <TableBody>
            {FIELDS.map(([label, get]) => {
              const differs = !['Patient no.', 'Registered'].includes(label) && !!get(keep) && !!get(other) && get(keep) !== get(other);
              return <TableRow key={label}><TableCell component="th" scope="row">{label}</TableCell><TableCell>{get(keep) || '—'}</TableCell><TableCell sx={differs ? { color: 'warning.main', fontWeight: 600 } : undefined}>{get(other) || '—'}</TableCell></TableRow>;
            })}
          </TableBody>
        </Table>
      )}
      <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} required placeholder="Registered at both branches" />
      <Box>
        <FormControlLabel control={<Checkbox checked={sure} onChange={(e) => setSure(e.target.checked)} />} label="I have checked with the patient: both records are the same person" />
        {tried && !sure && <Alert severity="warning">Choose the other record, check with the patient, and tick this box first.</Alert>}
        <Typography variant="body2" color="text.secondary">This cannot be undone on the screen. Medical notes of two people must never be mixed.</Typography>
      </Box>
    </FormDialog>
  );
}
