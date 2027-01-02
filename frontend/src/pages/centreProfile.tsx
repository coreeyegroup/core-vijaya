import { Box, Button, FormControlLabel, MenuItem, Switch, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../api/generated/core-vijaya';
import { useAction } from '../api/useAction';
import { FormDialog } from '../components/FormDialog';
import { ProblemAlert } from '../components/ProblemAlert';
import { KeyValue, Section } from '../components/Section';

/** The address on one line, without the empty parts. */
export function centreAddress(p: api.CentreProfile) {
  const city = [p.city, p.pincode].filter(Boolean).join(' ');
  return [p.addressLine1, p.addressLine2, city, p.state].filter(Boolean).join(', ');
}

export function useCentreProfile(centreId?: string) {
  return useQuery({ queryKey: ['centre-profile', centreId], queryFn: () => api.centreProfile(centreId ?? ''), enabled: !!centreId });
}

export function CentreDetails({ centre, canEdit }: { centre: api.CentreView; canEdit: boolean }) {
  const profile = useCentreProfile(centre.id);
  const [editing, setEditing] = useState(false);
  const [printing, setPrinting] = useState(false);
  const p = profile.data;
  return (
    <Section title="Details" description="Printed on bills and shown to staff." actions={canEdit && p && <><Button onClick={() => setPrinting(true)}>Edit printing</Button><Button variant="contained" onClick={() => setEditing(true)}>Edit details</Button></>}>
      <ProblemAlert error={profile.error} />
      {p && (
        <KeyValue items={[
          ['Name', p.name], ['Main branch', p.main ? 'Yes' : 'No'], ['Code', p.code], ['Type', centre.centreType], ['Location', centre.nodeName],
          ['Address', centreAddress(p) || undefined], ['Landmark', p.landmark], ['Phone', p.phone], ['Mobile', p.mobile], ['Email', p.email],
          ['Timings', p.timings], ['Legal entity', p.legalEntityName], ['GSTIN', p.gstin], ['Clinic registration no.', p.registrationNo],
          ['Consultation fee', p.paymentTiming === 'BEFORE_CONSULTATION' ? 'Collected before the doctor' : 'Collected after the doctor'],
          ['Reception prints prescriptions', p.deskPrints ? 'Yes' : 'No'], ['Note on printed papers', p.printNote],
          ['Signs out when not used for', `${p.idleMinutes ?? 30} minutes`],
          ['Token slip', TOKEN_PAPER[p.tokenPaper ?? 'MM80']], ['Prescriptions, bills and forms', p.sheetPaper],
          ['Heading on the papers', p.letterheadMm ? `Your own letterhead, ${p.letterheadMm} mm` : 'Printed by the program'],
          ['Status', centre.status], ['Created', centre.createdAt?.slice(0, 10)],
        ]} />
      )}
      {p && editing && <EditCentre p={p} onClose={() => setEditing(false)} />}
      {p && printing && <EditPrinting p={p} onClose={() => setPrinting(false)} />}
    </Section>
  );
}

const TOKEN_PAPER: Record<string, string> = { MM80: 'Receipt roll 80 mm', MM58: 'Receipt roll 58 mm', A5: 'A5 sheet', A4: 'A4 sheet' };

function EditPrinting({ p, onClose }: { p: api.CentreProfile; onClose: () => void }) {
  const [tokenPaper, setTokenPaper] = useState(p.tokenPaper ?? 'MM80');
  const [sheetPaper, setSheetPaper] = useState(p.sheetPaper ?? 'A4');
  const [mm, setMm] = useState(String(p.letterheadMm ?? 0));
  const action = useAction((b: api.PrintSettings) => api.updatePrintSettings(p.centreId ?? '', b), { invalidate: [['centre-profile'], ['centre']], success: 'Print sizes saved', onDone: onClose });
  return (
    <FormDialog open title={`Printing at ${p.name}`} submitLabel="Save" onClose={onClose} busy={action.isPending} error={action.error}
      onSubmit={() => action.mutate({ tokenPaper, sheetPaper, letterheadMm: Number(mm), expectedVersion: p.version ?? 0 } as api.PrintSettings)}>
      <TextField select label="Token slip" value={tokenPaper} onChange={(e) => setTokenPaper(e.target.value)}>
        {Object.entries(TOKEN_PAPER).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
      </TextField>
      <TextField select label="Prescriptions, bills and forms" value={sheetPaper} onChange={(e) => setSheetPaper(e.target.value)}>
        <MenuItem value="A4">A4</MenuItem><MenuItem value="A5">A5 (half of A4)</MenuItem>
      </TextField>
      <TextField label="Height of your pre-printed letterhead (mm)" type="number" value={mm} onChange={(e) => setMm(e.target.value)} helperText="0 if the program prints the heading. Otherwise measure from the top of the paper to the end of your heading, up to 90." />
      <Typography variant="body2" color="text.secondary">Choose the same paper size once in the printer window of the browser. Then print one test paper.</Typography>
    </FormDialog>
  );
}

function EditCentre({ p, onClose }: { p: api.CentreProfile; onClose: () => void }) {
  const [main, setMain] = useState(!!p.main);
  const [f, setF] = useState({
    name: p.name ?? '', addressLine1: p.addressLine1 ?? '', addressLine2: p.addressLine2 ?? '', landmark: p.landmark ?? '', city: p.city ?? '',
    state: p.state ?? '', pincode: p.pincode ?? '', phone: p.phone ?? '', mobile: p.mobile ?? '', email: p.email ?? '', timings: p.timings ?? '',
    gstin: p.gstin ?? '', registrationNo: p.registrationNo ?? '', printNote: p.printNote ?? '',
  });
  const [paymentTiming, setPaymentTiming] = useState(p.paymentTiming ?? 'AFTER_CONSULTATION');
  const [deskPrints, setDeskPrints] = useState(!!p.deskPrints);
  const [idleMinutes, setIdleMinutes] = useState(String(p.idleMinutes ?? 30));
  const field = (k: keyof typeof f) => ({ value: f[k], onChange: (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value }) });
  const action = useAction((b: api.UpdateCentre) => api.updateCentreProfile(p.centreId ?? '', b), {
    invalidate: [['centre-profile'], ['centre'], ['centres']], success: 'Branch details saved', onDone: onClose,
  });
  return (
    <FormDialog open title={`Edit ${p.name}`} submitLabel="Save details" onClose={onClose} busy={action.isPending} error={action.error} maxWidth="md"
      onSubmit={() => action.mutate({ ...f, gstin: f.gstin.trim().toUpperCase(), main, paymentTiming, deskPrints, idleMinutes: Number(idleMinutes), expectedVersion: p.version ?? 0 })}>
      <TextField label="Name" required {...field('name')} />
      <Box>
        <FormControlLabel control={<Switch checked={main} onChange={(e) => setMain(e.target.checked)} />} label="Main branch" />
        <Typography variant="body2" color="text.secondary">Only one branch is the main one. Turning this on moves it from the current main branch.</Typography>
      </Box>
      <TextField label="Address line 1" {...field('addressLine1')} />
      <TextField label="Address line 2" {...field('addressLine2')} />
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
        <TextField label="Landmark" {...field('landmark')} />
        <TextField label="City" {...field('city')} />
        <TextField label="State" {...field('state')} />
        <TextField label="PIN code" {...field('pincode')} />
        <TextField label="Phone" type="tel" {...field('phone')} />
        <TextField label="Mobile" type="tel" {...field('mobile')} />
        <TextField label="Email" type="email" {...field('email')} />
        <TextField label="Timings" placeholder="Mon to Sat, 9:00 am to 9:30 pm" {...field('timings')} />
        <TextField label="GSTIN" {...field('gstin')} />
        <TextField label="Clinic registration number" {...field('registrationNo')} />
      </Box>
      <TextField select label="Consultation fee is collected" value={paymentTiming} onChange={(e) => setPaymentTiming(e.target.value as typeof paymentTiming)}
        helperText="“Before” marks patients who have not paid yet. It never stops the doctor from seeing them.">
        <MenuItem value="AFTER_CONSULTATION">After the doctor</MenuItem>
        <MenuItem value="BEFORE_CONSULTATION">Before the doctor</MenuItem>
      </TextField>
      <Box>
        <FormControlLabel control={<Switch checked={deskPrints} onChange={(e) => setDeskPrints(e.target.checked)} />} label="Reception may print prescriptions" />
        <Typography variant="body2" color="text.secondary">Reception then sees medicines, advice and lens power on the printed paper, not the diagnosis or the doctor’s notes.</Typography>
      </Box>
      <TextField label="Sign out when nobody uses the computer for (minutes)" type="number" value={idleMinutes} onChange={(e) => setIdleMinutes(e.target.value)} helperText="5 to 120. A warning shows one minute before." />
      <TextField label="Note at the foot of printed papers" placeholder="Emergency number, holidays" multiline minRows={2} {...field('printNote')} />
    </FormDialog>
  );
}
