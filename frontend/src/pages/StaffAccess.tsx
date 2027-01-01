import { Alert, Box, Button, Checkbox, Chip, FormControlLabel, IconButton, MenuItem, Paper, Stack, Switch, Table, TableBody, TableCell, TableHead, TableRow, TextField, Tooltip, Typography } from '@mui/material';
import DeleteIcon from '@mui/icons-material/DeleteOutlined';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link as RouterLink } from 'react-router';

import * as api from '../api/generated/core-vijaya';
import { useAction } from '../api/useAction';
import { DataTable } from '../components/DataTable';
import { FormDialog } from '../components/FormDialog';
import { PageHeader } from '../components/PageHeader';
import { ProblemAlert } from '../components/ProblemAlert';
import { Section } from '../components/Section';

const KEY = [['staff-access'], ['users'], ['people'], ['establishments']];
const shrink = { inputLabel: { shrink: true } } as const;

/** One row per person, one column per branch. A switch gives or removes a role there at once. */
export function StaffAccess() {
  const data = useQuery({ queryKey: ['staff-access'], queryFn: () => api.staffAccess() });
  const [filter, setFilter] = useState('');
  const [dialog, setDialog] = useState<{ kind: 'add' } | { kind: 'role' | 'login' | 'reset'; person: api.StaffMember } | undefined>();
  const branches = data.data?.branches ?? [];
  const roles = data.data?.roles ?? [];
  const words = filter.toLowerCase().split(/\s+/).filter(Boolean);
  const staff = (data.data?.staff ?? []).filter((s) => {
    const text = `${s.name} ${s.username} ${(s.grants ?? []).map((g) => `${g.roleName} ${g.scopeName}`).join(' ')}`.toLowerCase();
    return words.every((w) => text.includes(w));
  });
  return (
    <>
      <PageHeader title="Staff and access" subtitle="Who works where. Switch a branch on or off; it takes effect at once and is recorded."
        actions={roles.length > 0 && <Button variant="contained" onClick={() => setDialog({ kind: 'add' })}>Add staff</Button>} />
      <ProblemAlert error={data.error} />
      <TextField label="Find a person, role or branch" value={filter} onChange={(e) => setFilter(e.target.value)} sx={{ mb: 1, width: { xs: '100%', sm: 340 } }} />
      <Paper sx={{ overflowX: 'auto', mb: 3 }}>
        <Table size="small" aria-label="Staff and their branches">
          <TableHead>
            <TableRow>
              <TableCell>Person</TableCell>
              {branches.map((b) => <TableCell key={b.centreId}>{b.name}</TableCell>)}
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {staff.length === 0 && <TableRow><TableCell colSpan={branches.length + 2}>{data.isLoading ? 'Loading…' : 'Nobody found.'}</TableCell></TableRow>}
            {staff.map((s) => <PersonRow key={s.userId} s={s} branches={branches} onRole={() => setDialog({ kind: 'role', person: s })} onLogin={() => setDialog({ kind: 'login', person: s })} onReset={() => setDialog({ kind: 'reset', person: s })} />)}
          </TableBody>
        </Table>
      </Paper>
      <Section title="Changes in the last 30 days" description="Manager and administrator changes are marked.">
        <DataTable rows={data.data?.recent} loading={data.isLoading} empty="No changes." rowKey={(r) => `${r.at}-${r.personName}-${r.roleName}-${r.on}`}
          columns={[
            { key: 'at', header: 'When', render: (r) => (r.at ? new Date(r.at).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Kolkata' }) : '—'), value: (r) => r.at },
            { key: 'who', header: 'Person', render: (r) => r.personName, value: (r) => r.personName },
            { key: 'what', header: 'Change', render: (r) => <><Chip size="small" label={r.on ? 'On' : 'Off'} color={r.on ? 'success' : 'default'} sx={{ mr: 1 }} />{r.roleName}{r.senior && <Chip size="small" color="warning" variant="outlined" label="Senior" sx={{ ml: 1 }} />}</>, value: (r) => r.roleName },
            { key: 'where', header: 'Where', render: (r) => r.scopeName, value: (r) => r.scopeName },
            { key: 'by', header: 'By', render: (r) => r.byName, value: (r) => r.byName },
          ]} />
      </Section>
      {dialog?.kind === 'add' && <AddStaffDialog branches={branches} roles={roles} onClose={() => setDialog(undefined)} />}
      {dialog?.kind === 'role' && <GiveRole person={dialog.person} branches={branches} roles={roles} onClose={() => setDialog(undefined)} />}
      {dialog?.kind === 'reset' && <ResetLoginDialog person={dialog.person} onClose={() => setDialog(undefined)} />}
      {dialog?.kind === 'login' && <LoginDialog person={dialog.person} onClose={() => setDialog(undefined)} />}
    </>
  );
}

function PersonRow({ s, branches, onRole, onLogin, onReset }: { s: api.StaffMember; branches: api.Branch[]; onRole: () => void; onLogin: () => void; onReset: () => void }) {
  const grants = s.grants ?? [];
  const wide = grants.filter((g) => !g.centreId);
  // A role switched off here stays on the screen, so it can be switched on again with one click.
  const [off, setOff] = useState<api.StaffGrant[]>([]);
  const action = useAction((b: api.SwitchAccess) => api.switchStaffAccess(s.userId ?? '', b), {
    invalidate: KEY, success: (r) => `Saved: ${r.name}`,
  });
  const flip = (g: api.StaffGrant, on: boolean) => {
    setOff((list) => [...list.filter((x) => x.roleId !== g.roleId || x.centreId !== g.centreId), ...(on ? [] : [g])]);
    action.mutate({ roleId: g.roleId ?? '', centreId: g.centreId ?? '', on, validTo: on ? g.validTo : undefined });
  };
  return (
    <TableRow sx={{ verticalAlign: 'top', opacity: s.loginActive ? 1 : 0.6 }}>
      <TableCell sx={{ minWidth: 190 }}>
        <RouterLink to={`/people/${s.personId}`}>{s.name}</RouterLink>
        <Typography variant="caption" color="text.secondary" component="div">{(s.username ?? '').toUpperCase()}</Typography>
        {!s.loginActive && <Chip size="small" label="Login closed" />}
        {wide.map((g) => <Chip key={`${g.roleId}-${g.scopeName}`} size="small" variant="outlined" label={`${g.roleName}: ${g.scopeName}`} sx={{ mt: 0.5 }} />)}
        <ProblemAlert error={action.error} />
      </TableCell>
      {branches.map((b) => {
        const here = grants.filter((g) => g.centreId === b.centreId);
        const gone = off.filter((g) => g.centreId === b.centreId && !here.some((h) => h.roleId === g.roleId));
        return (
          <TableCell key={b.centreId} sx={{ minWidth: 200 }}>
            {[...here.map((g) => ({ g, on: true })), ...gone.map((g) => ({ g, on: false }))].map(({ g, on }) => (
              <Box key={g.roleId} sx={{ display: 'flex', alignItems: 'center' }}>
                <Switch size="small" checked={on} disabled={!g.editable || action.isPending} onChange={(e) => flip(g, e.target.checked)}
                  slotProps={{ input: { 'aria-label': `${g.roleName} at ${b.name} for ${s.name}` } }} />
                <Typography variant="body2">{g.roleName}{g.validTo && <Typography component="span" variant="caption" color="text.secondary"> until {g.validTo}</Typography>}</Typography>
              </Box>
            ))}
            {here.length + gone.length === 0 && <Typography variant="body2" color="text.secondary">{wide.length > 0 ? 'Included' : 'Off'}</Typography>}
          </TableCell>
        );
      })}
      <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
        {s.editable ? (
          <>
            {s.loginActive && <Button size="small" onClick={onRole}>Add role…</Button>}
            {s.loginActive && grants.length > 0 && <Button size="small" onClick={onReset}>Reset login…</Button>}
            <Button size="small" color={s.loginActive ? 'error' : 'primary'} onClick={onLogin}>{s.loginActive ? 'Leaver…' : 'Open login…'}</Button>
          </>
        ) : s.lockedReason && (
          <Tooltip title={s.lockedReason}><Chip size="small" label="Locked" variant="outlined" tabIndex={0} aria-label={`Locked: ${s.lockedReason}`} /></Tooltip>
        )}
      </TableCell>
    </TableRow>
  );
}

function rolesAt(roles: api.GivableRole[], centreId: string) {
  return roles.filter((r) => (r.centreIds ?? []).includes(centreId));
}

function GiveRole({ person, branches, roles, onClose }: { person: api.StaffMember; branches: api.Branch[]; roles: api.GivableRole[]; onClose: () => void }) {
  const open = branches.filter((b) => rolesAt(roles, b.centreId ?? '').length > 0);
  const [centreId, setCentreId] = useState(open.length === 1 ? open[0]?.centreId ?? '' : '');
  const [roleId, setRoleId] = useState('');
  const [validTo, setValidTo] = useState('');
  const action = useAction((b: api.SwitchAccess) => api.switchStaffAccess(person.userId ?? '', b), { invalidate: KEY, success: `Access given to ${person.name}`, onDone: onClose });
  return (
    <FormDialog open title={`Add a role for ${person.name}`} submitLabel="Switch on" onClose={onClose} busy={action.isPending} error={action.error}
      onSubmit={() => action.mutate({ roleId, centreId, on: true, validTo: validTo || undefined })}>
      <TextField select label="Branch" value={centreId} onChange={(e) => { setCentreId(e.target.value); setRoleId(''); }} required>
        {open.map((b) => <MenuItem key={b.centreId} value={b.centreId}>{b.name}</MenuItem>)}
      </TextField>
      <TextField select label="Role" value={roleId} onChange={(e) => setRoleId(e.target.value)} required disabled={!centreId}>
        {rolesAt(roles, centreId).map((r) => <MenuItem key={r.roleId} value={r.roleId}>{r.name}</MenuItem>)}
      </TextField>
      <TextField label="Last day (optional)" type="date" value={validTo} onChange={(e) => setValidTo(e.target.value)} slotProps={shrink} helperText="For temporary cover. Access ends by itself after this day." />
    </FormDialog>
  );
}

function LoginDialog({ person, onClose }: { person: api.StaffMember; onClose: () => void }) {
  const closing = !!person.loginActive;
  const [reason, setReason] = useState('');
  const action = useAction((b: api.SetStaffLogin) => api.setStaffLogin(person.userId ?? '', b), {
    invalidate: KEY, success: closing ? 'Login closed and every branch switched off' : 'Login open again', onDone: onClose,
  });
  return (
    <FormDialog open title={closing ? `${person.name} is leaving` : `Open the login of ${person.name}`} submitLabel={closing ? 'Close login' : 'Open login'} onClose={onClose}
      busy={action.isPending} error={action.error} onSubmit={() => action.mutate({ active: !closing, reason })}
      intro={<Alert severity={closing ? 'warning' : 'info'}>{closing
        ? 'This switches off every branch and signs the person out now. Their past work stays in the records.'
        : 'The login works again, without any access. Add the roles next.'}</Alert>}>
      <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} required autoFocus />
    </FormDialog>
  );
}

/** Forgotten password, or a lost or new phone. */
function ResetLoginDialog({ person, onClose }: { person: api.StaffMember; onClose: () => void }) {
  const [password, setPassword] = useState(true);
  const [phone, setPhone] = useState(false);
  const [reason, setReason] = useState('');
  const [done, setDone] = useState<api.LoginReset | undefined>();
  const action = useAction(() => api.resetStaffLogin(person.userId ?? '', { password, phone, reason }), { invalidate: KEY, onDone: setDone });
  if (done) {
    return (
      <FormDialog open title="Login reset" submitLabel="Done" onClose={onClose} onSubmit={onClose}>
        <Alert severity="success">{done.name} signs in with login id <strong>{(done.username ?? '').toUpperCase()}</strong>.</Alert>
        <Alert severity="warning">
          {done.temporaryPassword && <>One-time password (shown only now): <code style={{ fontSize: 15 }}>{done.temporaryPassword}</code><br /></>}{done.instructions}
        </Alert>
      </FormDialog>
    );
  }
  return (
    <FormDialog open title={`Reset the login of ${person.name}`} submitLabel="Reset" onClose={onClose} busy={action.isPending} error={action.error}
      onSubmit={() => action.mutate(undefined)}
      intro={<Alert severity="warning">First make sure it is really {person.name} who asks: in person, or by calling their known number. They are signed out now.</Alert>}>
      <Box>
        <FormControlLabel control={<Checkbox checked={password} onChange={(e) => setPassword(e.target.checked)} />} label="Forgot the password" />
        <FormControlLabel control={<Checkbox checked={phone} onChange={(e) => setPhone(e.target.checked)} />} label="Lost or changed the phone with the code app" />
      </Box>
      <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} required autoFocus />
    </FormDialog>
  );
}

interface Line { roleId: string; centreId: string; validTo: string }

function AddStaffDialog({ branches, roles, onClose }: { branches: api.Branch[]; roles: api.GivableRole[]; onClose: () => void }) {
  const open = branches.filter((b) => rolesAt(roles, b.centreId ?? '').length > 0);
  const first: Line = { roleId: '', centreId: open.length === 1 ? open[0]?.centreId ?? '' : '', validTo: '' };
  const [f, setF] = useState({ title: '', givenName: '', familyName: '', email: '', mobile: '', registrationNo: '' });
  const [lines, setLines] = useState<Line[]>([first]);
  const [testLogin, setTestLogin] = useState(false);
  const [created, setCreated] = useState<api.UserCreated | undefined>();
  const field = (k: keyof typeof f) => ({ value: f[k], onChange: (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value }) });
  const change = (i: number, part: Partial<Line>) => setLines(lines.map((l, n) => (n === i ? { ...l, ...part } : l)));
  const action = useAction((b: api.AddStaff) => api.addStaff(b), { invalidate: KEY, onDone: setCreated });
  if (created) {
    return (
      <FormDialog open title="Staff member added" submitLabel="Done" onClose={onClose} onSubmit={onClose}>
        <Alert severity="success">{created.user?.personName} can sign in with login id <strong>{(created.user?.username ?? '').toUpperCase()}</strong>.</Alert>
        <Alert severity="warning">
          One-time password (shown only now): <code style={{ fontSize: 15 }}>{created.temporaryPassword}</code><br />{created.instructions}
        </Alert>
      </FormDialog>
    );
  }
  return (
    <FormDialog open title="Add staff" submitLabel="Add and create login" onClose={onClose} busy={action.isPending} error={action.error} maxWidth="md"
      onSubmit={() => action.mutate({ ...f, testLogin, access: lines.map((l) => ({ roleId: l.roleId, centreId: l.centreId, validTo: l.validTo || undefined })) })}>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
        <TextField select label="Title" {...field('title')}>
          <MenuItem value="">None</MenuItem>
          {['Dr.', 'Mr.', 'Ms.', 'Mrs.'].map((t) => <MenuItem key={t} value={t}>{t}</MenuItem>)}
        </TextField>
        <TextField label="Mobile" type="tel" {...field('mobile')} />
        <TextField label="First name" required {...field('givenName')} />
        <TextField label="Last name" required {...field('familyName')} />
        <TextField label="Email" type="email" required {...field('email')} />
        <TextField label="Doctor registration number" {...field('registrationNo')} helperText="Doctors only" />
      </Box>
      <Typography variant="subtitle2">Works as</Typography>
      {lines.map((l, i) => (
        <Stack key={i} direction={{ xs: 'column', sm: 'row' }} spacing={1}>
          <TextField select fullWidth label="Branch" value={l.centreId} onChange={(e) => change(i, { centreId: e.target.value, roleId: '' })} required>
            {open.map((b) => <MenuItem key={b.centreId} value={b.centreId}>{b.name}</MenuItem>)}
          </TextField>
          <TextField select fullWidth label="Role" value={l.roleId} onChange={(e) => change(i, { roleId: e.target.value })} required disabled={!l.centreId}>
            {rolesAt(roles, l.centreId).map((r) => <MenuItem key={r.roleId} value={r.roleId}>{r.name}</MenuItem>)}
          </TextField>
          <TextField fullWidth label="Last day (optional)" type="date" value={l.validTo} onChange={(e) => change(i, { validTo: e.target.value })} slotProps={shrink} />
          {lines.length > 1 && <IconButton aria-label="Remove this role" onClick={() => setLines(lines.filter((_, n) => n !== i))}><DeleteIcon /></IconButton>}
        </Stack>
      ))}
      <Box><Button onClick={() => setLines([...lines, { roleId: '', centreId: '', validTo: '' }])}>Add another branch or role</Button></Box>
      <Box>
        <FormControlLabel control={<Checkbox checked={testLogin} onChange={(e) => setTestLogin(e.target.checked)} />} label="Test login, for practice" />
        {testLogin && <Alert severity="info">The login id starts with T. It opens only test patients, and this cannot be changed later.</Alert>}
      </Box>
    </FormDialog>
  );
}
