import { Alert, Box, Button, Chip, MenuItem, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../api/generated/core-vijaya';
import { useAction } from '../api/useAction';
import { useSession } from '../auth/session';
import { DataTable } from '../components/DataTable';
import { FormDialog } from '../components/FormDialog';
import { PageHeader } from '../components/PageHeader';
import { ProblemAlert } from '../components/ProblemAlert';
import { KeyValue, Section } from '../components/Section';

const TITLES = ['Dr.', 'Mr.', 'Ms.', 'Mrs.'];
const two = { display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 } as const;

/** Name as people say it, with the title. */
export function fullName(p?: { title?: string; givenName?: string; familyName?: string }) {
  return [p?.title, p?.givenName, p?.familyName].filter(Boolean).join(' ');
}

function registration(p: api.PersonProfile) {
  if (!p.registrationNo) {
    return undefined;
  }
  const expired = !!p.registrationValidTo && p.registrationValidTo < new Date().toISOString().slice(0, 10);
  return (
    <>
      {[p.registrationNo, p.registrationCouncil].filter(Boolean).join(', ')}
      {p.registrationValidTo && <> · valid to {p.registrationValidTo}</>}
      {expired && <Chip size="small" color="error" label="Expired" sx={{ ml: 1 }} />}
    </>
  );
}

function ProfileFacts({ p }: { p: api.PersonProfile }) {
  return (
    <KeyValue items={[
      ['Name', fullName(p)],
      ['Login id (employee no.)', p.employeeNo],
      ['Mobile', p.mobile],
      ['Email', p.email],
      ['Qualification', p.qualification],
      ['Specialisation', p.specialisation],
      ['Professional registration', registration(p)],
      ['Joined', p.joinedOn],
      ...(p.privateVisible ? [
        ['Alternate phone', p.alternatePhone],
        ['Address', p.address],
        ['Emergency contact', [p.emergencyContactName, p.emergencyContactPhone].filter(Boolean).join(', ') || undefined],
      ] as Array<[string, string | undefined]> : []),
    ]} />
  );
}

/** The staff record on a person's page; administrators can edit it. */
export function PersonProfileSection({ personId }: { personId: string }) {
  const profile = useQuery({ queryKey: ['person-profile', personId], queryFn: () => api.personProfile(personId) });
  const [editing, setEditing] = useState(false);
  const p = profile.data;
  return (
    <Section title="Profile" actions={p?.editable && <Button variant="contained" onClick={() => setEditing(true)}>Edit profile</Button>}>
      <ProblemAlert error={profile.error} />
      {p && <ProfileFacts p={p} />}
      {p && editing && <EditPerson p={p} onClose={() => setEditing(false)} />}
    </Section>
  );
}

function EditPerson({ p, onClose }: { p: api.PersonProfile; onClose: () => void }) {
  const [f, setF] = useState({
    title: p.title ?? '', givenName: p.givenName ?? '', familyName: p.familyName ?? '', email: p.email ?? '', mobile: p.mobile ?? '',
    qualification: p.qualification ?? '', specialisation: p.specialisation ?? '', registrationNo: p.registrationNo ?? '',
    registrationCouncil: p.registrationCouncil ?? '', registrationValidTo: p.registrationValidTo ?? '', joinedOn: p.joinedOn ?? '',
    alternatePhone: p.alternatePhone ?? '', address: p.address ?? '', emergencyContactName: p.emergencyContactName ?? '',
    emergencyContactPhone: p.emergencyContactPhone ?? '',
  });
  const field = (k: keyof typeof f) => ({ value: f[k], onChange: (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value }) });
  const date = { type: 'date', slotProps: { inputLabel: { shrink: true } } } as const;
  const action = useAction((b: api.UpdatePerson) => api.updatePersonProfile(p.personId ?? '', b), {
    invalidate: [['person-profile', p.personId], ['person', p.personId], ['people'], ['users'], ['my-profile']], success: 'Profile saved', onDone: onClose,
  });
  return (
    <FormDialog open title={`Edit profile of ${fullName(p)}`} submitLabel="Save profile" onClose={onClose} busy={action.isPending} error={action.error} maxWidth="md"
      intro={<Typography variant="body2" color="text.secondary">The login id {p.employeeNo} does not change. Changing the name or email also updates the login account.</Typography>}
      onSubmit={() => action.mutate({ ...f, registrationValidTo: f.registrationValidTo || undefined, joinedOn: f.joinedOn || undefined, expectedVersion: p.version ?? 0 })}>
      <Box sx={two}>
        <TextField select label="Title" {...field('title')}>
          <MenuItem value="">None</MenuItem>
          {TITLES.map((t) => <MenuItem key={t} value={t}>{t}</MenuItem>)}
        </TextField>
        <TextField label="Joined on" {...date} {...field('joinedOn')} />
        <TextField label="First name" required {...field('givenName')} />
        <TextField label="Last name" required {...field('familyName')} />
        <TextField label="Mobile" type="tel" {...field('mobile')} />
        <TextField label="Email" type="email" required {...field('email')} />
      </Box>
      <Typography variant="subtitle2">Professional details</Typography>
      <Box sx={two}>
        <TextField label="Qualification" placeholder="MBBS, MS (Ophthalmology)" {...field('qualification')} />
        <TextField label="Specialisation" {...field('specialisation')} />
        <TextField label="Registration number" {...field('registrationNo')} helperText="Needed for doctors" />
        <TextField label="Registration council" placeholder="Karnataka Medical Council" {...field('registrationCouncil')} />
        <TextField label="Registration valid to" {...date} {...field('registrationValidTo')} />
      </Box>
      <Typography variant="subtitle2">Private details (this person and administrators only)</Typography>
      <PrivateFields field={field} />
    </FormDialog>
  );
}

type PrivateKey = 'alternatePhone' | 'address' | 'emergencyContactName' | 'emergencyContactPhone';

function PrivateFields({ field }: { field: (k: PrivateKey) => { value: string; onChange: (e: { target: { value: string } }) => void } }) {
  return (
    <>
      <TextField label="Address" multiline minRows={2} {...field('address')} />
      <Box sx={two}>
        <TextField label="Alternate phone" type="tel" {...field('alternatePhone')} />
        <TextField label="Emergency contact name" {...field('emergencyContactName')} />
        <TextField label="Emergency contact phone" type="tel" {...field('emergencyContactPhone')} />
      </Box>
    </>
  );
}

/** The signed-in person's own record, branches and access. */
export function MyProfile() {
  const { me } = useSession();
  const profile = useQuery({ queryKey: ['my-profile'], queryFn: () => api.myProfile() });
  const [editing, setEditing] = useState(false);
  const p = profile.data;
  return (
    <>
      <PageHeader title="My profile" subtitle={<>{me.displayName} · login id <strong>{(me.username ?? '').toUpperCase()}</strong></>}
        actions={p && <Button variant="contained" onClick={() => setEditing(true)}>Edit my contact details</Button>} />
      <ProblemAlert error={profile.error} />
      {p && <Section title="Details" description="Name, email and professional details are changed by an administrator."><ProfileFacts p={p} /></Section>}
      <Section title="Where I work">
        <DataTable rows={me.postings} rowKey={(r) => `${r.centreId}-${r.positionTitle}`} empty="No branch posting. Access may still cover the whole organisation."
          columns={[
            { key: 'centre', header: 'Branch', render: (r) => r.centreName },
            { key: 'position', header: 'Position', render: (r) => r.positionTitle },
            { key: 'department', header: 'Department', render: (r) => r.departmentName ?? '—' },
          ]} />
      </Section>
      <Section title="My access">
        <DataTable rows={(me.roles ?? []).filter((r) => r.kind === 'ACCESS')} rowKey={(r) => `${r.roleName}-${r.scopeName}`} empty="No access given yet."
          columns={[
            { key: 'role', header: 'Role', render: (r) => r.roleName },
            { key: 'scope', header: 'Where', render: (r) => r.scopeName },
            { key: 'to', header: 'Until', render: (r) => r.validTo ?? 'Open' },
          ]} />
      </Section>
      {p && editing && <EditMine p={p} onClose={() => setEditing(false)} />}
    </>
  );
}

function EditMine({ p, onClose }: { p: api.PersonProfile; onClose: () => void }) {
  const [f, setF] = useState({
    mobile: p.mobile ?? '', alternatePhone: p.alternatePhone ?? '', address: p.address ?? '',
    emergencyContactName: p.emergencyContactName ?? '', emergencyContactPhone: p.emergencyContactPhone ?? '',
  });
  const field = (k: keyof typeof f) => ({ value: f[k], onChange: (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value }) });
  const action = useAction((b: api.UpdateMyProfile) => api.updateMyProfile(b), {
    invalidate: [['my-profile'], ['person-profile', p.personId]], success: 'Your details are saved', onDone: onClose,
  });
  return (
    <FormDialog open title="Edit my contact details" submitLabel="Save" onClose={onClose} busy={action.isPending} error={action.error}
      intro={<Alert severity="info">Your address and emergency contact are visible only to you and administrators.</Alert>}
      onSubmit={() => action.mutate({ ...f, expectedVersion: p.version ?? 0 })}>
      <TextField label="Mobile" type="tel" autoFocus {...field('mobile')} />
      <PrivateFields field={field} />
    </FormDialog>
  );
}
