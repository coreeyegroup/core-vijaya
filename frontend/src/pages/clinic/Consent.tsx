import { Alert, Box, Button, Checkbox, Divider, FormControlLabel, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { Link as RouterLink, useParams } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { FormDialog } from '../../components/FormDialog';
import { ProblemAlert } from '../../components/ProblemAlert';
import { Section } from '../../components/Section';
import { ageSex, dateLabel, eyeLabel, useWorkingCentre } from './common';
import { Heading, INK, PrintBar } from './paper';

const KINDS: Array<[string, string]> = [
  ['CARE_AND_RECORDS', 'Examination, treatment and keeping records'],
  ['MESSAGES', 'Reminders by phone, SMS or WhatsApp'],
];

export function ConsentSection({ patient }: { patient: api.PatientView }) {
  const session = useSession();
  const list = useQuery({ queryKey: ['patient', patient.id, 'consents'], queryFn: () => api.consents(patient.id!) });
  const [open, setOpen] = useState(false);
  const canRecord = session.hasAnywhere('patient.register') && patient.status !== 'MERGED';
  return (
    <Section title="Consent" actions={
      <>
        <Button component={RouterLink} to={`/patients/${patient.id}/print/consent`}>Print form</Button>
        {canRecord && <Button onClick={() => setOpen(true)}>Record…</Button>}
      </>
    }>
      <Paper sx={{ p: 1.5 }}>
        <ProblemAlert error={list.error} />
        {list.data && KINDS.map(([kind, label]) => {
          const c = list.data.find((x) => x.kind === kind);
          return (
            <Box key={kind} sx={{ mb: 1 }}>
              <Typography variant="body2">{label}: <strong>{c ? (c.granted ? 'Yes' : 'No') : 'Not asked yet'}</strong></Typography>
              {c && <Typography variant="caption" color="text.secondary">{dateLabel(c.recordedAt?.slice(0, 10))}, {c.method === 'SIGNED_PAPER' ? 'signed paper' : 'told to staff'}{c.givenBy ? `, by ${c.givenBy}` : ''} · {c.recordedByName}</Typography>}
            </Box>
          );
        })}
      </Paper>
      {open && <RecordConsent patient={patient} onClose={() => setOpen(false)} />}
    </Section>
  );
}

function RecordConsent({ patient, onClose }: { patient: api.PatientView; onClose: () => void }) {
  const [kind, setKind] = useState('CARE_AND_RECORDS');
  const [granted, setGranted] = useState('yes');
  const [method, setMethod] = useState('SIGNED_PAPER');
  const [givenBy, setGivenBy] = useState('');
  const [other, setOther] = useState(false);
  const action = useAction(() => api.recordConsent(patient.id!, { kind, granted: granted === 'yes', method, givenBy: other ? givenBy : undefined }),
    { invalidate: [['patient', patient.id!]], success: 'Consent recorded', onDone: onClose });
  return (
    <FormDialog open title={`Consent of ${patient.fullName}`} submitLabel="Record" onClose={onClose} onSubmit={() => action.mutate(undefined)} busy={action.isPending} error={action.error}>
      <TextField select label="For" value={kind} onChange={(e) => setKind(e.target.value)}>{KINDS.map(([k, l]) => <MenuItem key={k} value={k}>{l}</MenuItem>)}</TextField>
      <Stack direction="row" spacing={2}>
        <TextField select label="Answer" value={granted} onChange={(e) => setGranted(e.target.value)}><MenuItem value="yes">Yes</MenuItem><MenuItem value="no">No, or taken back</MenuItem></TextField>
        <TextField select label="How" value={method} onChange={(e) => setMethod(e.target.value)}><MenuItem value="SIGNED_PAPER">Signed paper</MenuItem><MenuItem value="VERBAL">Told to staff</MenuItem></TextField>
      </Stack>
      <FormControlLabel control={<Checkbox checked={other} onChange={(e) => setOther(e.target.checked)} />} label="A parent or guardian answered" />
      {other && <TextField label="Name of the parent or guardian" value={givenBy} onChange={(e) => setGivenBy(e.target.value)} required />}
    </FormDialog>
  );
}

function Form({ centreId, title, back, backLabel, children, signs }: { centreId?: string; title: string; back: string; backLabel: string; children: ReactNode; signs: string[] }) {
  return (
    <>
      <PrintBar back={back} label={backLabel} />
      <Alert severity="warning" sx={{ displayPrint: 'none', mb: 2, maxWidth: 820 }}>Draft wording. Your doctor and lawyer must approve it, and a Kannada version, before you use it with real patients.</Alert>
      <Paper sx={{ p: 4, maxWidth: 820, '& p': { mb: 1.5 }, '@media print': { ...INK, maxWidth: 'none' } }}>
        <Heading centreId={centreId} />
        <Divider sx={{ my: 2 }} />
        <Typography variant="h2" component="h1" sx={{ mb: 2, textAlign: 'center' }}>{title}</Typography>
        {children}
        <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 4, mt: 4 }}>
          {signs.map((s) => <Box key={s} sx={{ borderTop: 1, borderColor: 'text.primary', pt: 0.5, mt: 4 }}><Typography variant="body2">{s}</Typography><Typography variant="body2">Name, date and time:</Typography></Box>)}
        </Box>
      </Paper>
    </>
  );
}

export function PatientConsentForm() {
  const { patientId = '' } = useParams();
  const { centreId } = useWorkingCentre();
  const q = useQuery({ queryKey: ['patient', patientId], queryFn: () => api.patient(patientId) });
  const p = q.data;
  if (q.error || !p) {
    return q.error ? <ProblemAlert error={q.error} /> : <Typography color="text.secondary">Loading…</Typography>;
  }
  return (
    <Form centreId={centreId ?? p.registeredCentreId} title="Consent for eye care and records" back={`/patients/${patientId}`} backLabel="Back to the patient"
      signs={['Patient, or parent or guardian', 'Staff member who explained this form']}>
      <Typography variant="body1"><strong>{p.fullName}</strong> · {ageSex(p.ageYears, p.sex)} · Patient no. {p.uhid}</Typography>
      <Typography variant="body1">☐ I agree to an eye examination and to the routine treatment that the doctor explains to me. This can include eye drops that blur my sight for some hours. I will not drive during that time.</Typography>
      <Typography variant="body1">☐ I agree that the clinic keeps my contact details, medical notes, prescriptions and bills, and uses them for my care at all its branches.</Typography>
      <Typography variant="body1">☐ I agree to reminders about my visits by phone, SMS or WhatsApp. This is optional. Saying no does not change my treatment.</Typography>
      <Typography variant="body1">I can ask what the clinic keeps about me, ask for mistakes to be corrected, and take back this consent at the reception. Any surgery needs a separate consent.</Typography>
      <Typography variant="body1">This form was explained to me in a language I understand: ______________________</Typography>
    </Form>
  );
}

export function SurgeryConsentForm() {
  const { surgeryId = '' } = useParams();
  const q = useQuery({ queryKey: ['surgery', surgeryId], queryFn: () => api.surgery(surgeryId) });
  const s = q.data;
  if (q.error || !s) {
    return q.error ? <ProblemAlert error={q.error} /> : <Typography color="text.secondary">Loading…</Typography>;
  }
  const line = '______________________________________________';
  return (
    <Form centreId={s.centreId} title="Consent for surgery" back={`/surgeries/${surgeryId}`} backLabel="Back to the surgery"
      signs={['Patient, or parent or guardian', 'Witness', 'Doctor who explained the surgery', 'Interpreter, if used']}>
      <Typography variant="body1"><strong>{s.patientName}</strong> · {ageSex(s.patientAge, s.patientSex)} · Patient no. {s.patientUhid}</Typography>
      <Typography variant="body1">Surgery: <strong>{s.procedureName}</strong></Typography>
      <Typography variant="body1">Eye: <strong>{eyeLabel(s.eye).toUpperCase()}</strong></Typography>
      <Typography variant="body1">Surgeon: {s.surgeonName ?? line} · Date: {s.surgeryDate ? dateLabel(s.surgeryDate) : '______________'}</Typography>
      <Typography variant="body1">The doctor explained to me why the surgery is advised, what is done, the kind of anaesthesia, the expected result, other choices, and what can happen without surgery.</Typography>
      <Typography variant="body1">Risks explained to me (written by the doctor): {line}</Typography>
      <Typography variant="body1">{line}{line}</Typography>
      <Typography variant="body1">My allergies and regular medicines: {line}</Typography>
      <Typography variant="body1">I could ask questions and they were answered. I understand that no result can be guaranteed. I can take back this consent at any time before the surgery starts.</Typography>
      <Typography variant="body1">This form was explained to me in a language I understand: ______________________</Typography>
    </Form>
  );
}
