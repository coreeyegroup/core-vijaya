import { Alert, Box, Button, Chip, MenuItem, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { KeyValue } from '../../components/Section';
import { StatusChip } from '../../components/StatusChip';
import { addDays, clock, dateLabel, money, NeedPermission, StatCard, StatRow, todayIst, useWorkingCentre } from './common';
import { PatientPicker } from './dialogs';

const STATUS: Record<string, string> = {
  PREAUTH_SENT: 'Approval asked', QUERY: 'Insurer has a question', PREAUTH_APPROVED: 'Approved', PREAUTH_REFUSED: 'Approval refused',
  CLAIM_SENT: 'Claim sent', SETTLED: 'Paid by insurer', REFUSED: 'Claim refused', CANCELLED: 'Cancelled',
};
/** The same steps as on the server. */
const NEXT: Record<string, string[]> = {
  PREAUTH_SENT: ['PREAUTH_APPROVED', 'QUERY', 'PREAUTH_REFUSED', 'CANCELLED'],
  QUERY: ['PREAUTH_SENT', 'PREAUTH_APPROVED', 'PREAUTH_REFUSED', 'CLAIM_SENT', 'SETTLED', 'REFUSED', 'CANCELLED'],
  PREAUTH_APPROVED: ['CLAIM_SENT', 'PREAUTH_SENT', 'CANCELLED'],
  PREAUTH_REFUSED: ['PREAUTH_SENT', 'CANCELLED'],
  CLAIM_SENT: ['SETTLED', 'QUERY', 'REFUSED', 'CANCELLED'],
  REFUSED: ['CLAIM_SENT'],
};
const KIND: Record<string, string> = { INSURER: 'Insurance company', TPA: 'TPA', CORPORATE: 'Company', GOVERNMENT: 'Government scheme' };
const ENDED = ['SETTLED', 'CANCELLED'];

/** Insurance claims of the branch, the ones to act on first. Money is still collected on the bill. */
export function Insurance() {
  const session = useSession();
  const { centreId, centreName } = useWorkingCentre();
  const ok = session.hasAtCentre('insurance.read', centreId);
  const manage = session.hasAtCentre('insurance.manage', centreId);
  const [tab, setTab] = useState('claims');
  const [starting, setStarting] = useState(false);
  const [open, setOpen] = useState<string | undefined>();
  const [payer, setPayer] = useState<api.PayerView | 'new' | undefined>();
  const claims = useQuery({ queryKey: ['claims', centreId], queryFn: () => api.claims(centreId!), enabled: ok && !!centreId });
  const payers = useQuery({ queryKey: ['payers'], queryFn: () => api.payers(), enabled: ok });
  const rows = claims.data ?? [];
  const live = rows.filter((c) => !ENDED.includes(c.status ?? ''));
  const today = todayIst();
  const due = live.filter((c) => c.actOn && c.actOn <= today);
  return (
    <>
      <PageHeader title="Insurance claims" subtitle={<>{centreName} · what was asked, approved and paid</>}
        actions={manage && <Button variant="contained" onClick={() => setStarting(true)}>New claim</Button>} />
      <NeedPermission ok={ok} what="insurance claims">
        <ProblemAlert error={claims.error ?? payers.error} />
        <StatRow>
          <StatCard label="To do today" value={due.length} tone={due.length ? 'warning' : undefined} />
          <StatCard label="Open claims" value={live.length} />
          <StatCard label="Waiting for money" value={money(rows.filter((c) => c.status === 'CLAIM_SENT').reduce((n, c) => n + (c.approvedAmount ?? c.askedAmount ?? 0), 0))} />
        </StatRow>
        <Tabs value={tab} onChange={(_, v: string) => setTab(v)} sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}>
          <Tab value="claims" label="Claims" />
          <Tab value="payers" label="Insurers" />
        </Tabs>
        {tab === 'claims' && (
          <DataTable rows={rows} rowKey={(r) => r.id ?? ''} loading={claims.isLoading} empty="No claims yet." onRowClick={(r) => setOpen(r.id)}
            columns={[
              { key: 'p', header: 'Patient', render: (r) => <>{r.patientName} <Typography component="span" variant="caption" color="text.secondary">{r.patientUhid}</Typography></>, value: (r) => `${r.patientName} ${r.patientUhid}` },
              { key: 'i', header: 'Insurer', render: (r) => <>{r.payerName} <Typography component="span" variant="caption" color="text.secondary">{r.claimNo}</Typography></>, value: (r) => `${r.payerName} ${r.claimNo ?? ''}` },
              { key: 's', header: 'Status', render: (r) => <Chip size="small" label={STATUS[r.status ?? '']} color={r.status === 'SETTLED' ? 'success' : ['QUERY', 'REFUSED', 'PREAUTH_REFUSED'].includes(r.status ?? '') ? 'warning' : 'default'} />, value: (r) => STATUS[r.status ?? ''] },
              { key: 'a', header: 'Look again on', render: (r) => r.actOn ? <Chip size="small" variant="outlined" color={r.actOn <= today ? 'warning' : 'default'} label={dateLabel(r.actOn)} /> : '–', value: (r) => r.actOn },
              { key: 'asked', header: 'Asked', align: 'right', render: (r) => money(r.askedAmount), value: (r) => r.askedAmount },
              { key: 'ok', header: 'Approved', align: 'right', render: (r) => r.approvedAmount != null ? money(r.approvedAmount) : '–', value: (r) => r.approvedAmount },
              { key: 'paid', header: 'Paid', align: 'right', render: (r) => r.settledAmount != null ? money(r.settledAmount) : '–', value: (r) => r.settledAmount },
            ]} />
        )}
        {tab === 'payers' && (
          <>
            {manage && <Button variant="contained" sx={{ mb: 1 }} onClick={() => setPayer('new')}>Add insurer</Button>}
            <DataTable rows={payers.data} rowKey={(r) => r.id ?? ''} loading={payers.isLoading} empty="No insurers yet." onRowClick={manage ? (r) => setPayer(r) : undefined}
              columns={[
                { key: 'n', header: 'Name', render: (r) => r.name, value: (r) => r.name },
                { key: 'k', header: 'Type', render: (r) => KIND[r.kind ?? ''], value: (r) => KIND[r.kind ?? ''] },
                { key: 'c', header: 'Contact', render: (r) => r.contact ?? '', value: (r) => r.contact },
                { key: 's', header: 'Status', render: (r) => <StatusChip status={r.status} /> },
              ]} />
          </>
        )}
      </NeedPermission>
      {starting && centreId && <StartClaim centreId={centreId} payers={(payers.data ?? []).filter((p) => p.status === 'ACTIVE')} onClose={() => setStarting(false)} />}
      {open && <ClaimDialog claimId={open} manage={manage} onClose={() => setOpen(undefined)} />}
      {payer && <PayerDialog payer={payer === 'new' ? undefined : payer} onClose={() => setPayer(undefined)} />}
    </>
  );
}

const decimal = { htmlInput: { inputMode: 'decimal' as const } };
const shrink = { inputLabel: { shrink: true } };

function BillSelect({ patientId, value, onChange }: { patientId?: string; value: string; onChange: (v: string) => void }) {
  const session = useSession();
  const bills = useQuery({ queryKey: ['patient', patientId, 'bills'], queryFn: () => api.patientBills(patientId!), enabled: !!patientId && session.hasAnywhere('billing.read') });
  return (
    <TextField select label="Bill (if there is one)" value={value} onChange={(e) => onChange(e.target.value)}>
      <MenuItem value="">No bill yet</MenuItem>
      {(bills.data ?? []).map((b) => <MenuItem key={b.id} value={b.id}>{b.billNo} · {money(b.netAmount)}</MenuItem>)}
    </TextField>
  );
}

function StartClaim({ centreId, payers, onClose }: { centreId: string; payers: api.PayerView[]; onClose: () => void }) {
  const [patient, setPatient] = useState<api.PatientView | undefined>();
  const [f, setF] = useState({ payerId: '', billId: '', policyNo: '', treatment: '', status: 'PREAUTH_SENT', asked: '', actOn: addDays(todayIst(), 2), note: '' });
  const set = (k: keyof typeof f) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  const save = useAction(() => api.startClaim(centreId, {
    patientId: patient!.id!, payerId: f.payerId, billId: f.billId || undefined, policyNo: f.policyNo || undefined, treatment: f.treatment, status: f.status,
    askedAmount: Number(f.asked), actOn: f.actOn || undefined, note: f.note || undefined,
  }), { invalidate: [['claims']], success: 'Claim saved', onDone: onClose });
  return (
    <FormDialog open title="New claim" submitLabel="Save" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error}
      intro={payers.length === 0 ? <Alert severity="info">Add the insurer first, in the tab Insurers.</Alert> : undefined}>
      <PatientPicker value={patient} onChange={setPatient} autoFocus />
      <TextField select label="Insurer" value={f.payerId} onChange={set('payerId')} required>
        {payers.map((p) => <MenuItem key={p.id} value={p.id}>{p.name}</MenuItem>)}
      </TextField>
      <TextField label="Policy or card number" value={f.policyNo} onChange={set('policyNo')} />
      <TextField label="Treatment" value={f.treatment} onChange={set('treatment')} required placeholder="Cataract surgery, right eye" />
      <TextField select label="What was sent?" value={f.status} onChange={set('status')}>
        <MenuItem value="PREAUTH_SENT">Approval before treatment</MenuItem>
        <MenuItem value="CLAIM_SENT">Claim after treatment</MenuItem>
      </TextField>
      <BillSelect patientId={patient?.id} value={f.billId} onChange={(billId) => setF({ ...f, billId })} />
      <Stack direction="row" spacing={2}>
        <TextField label="Amount asked" value={f.asked} onChange={set('asked')} required slotProps={decimal} />
        <TextField label="Look again on" type="date" value={f.actOn} onChange={set('actOn')} slotProps={shrink} />
      </Stack>
      <TextField label="Note" value={f.note} onChange={set('note')} />
    </FormDialog>
  );
}

function ClaimDialog({ claimId, manage, onClose }: { claimId: string; manage: boolean; onClose: () => void }) {
  const q = useQuery({ queryKey: ['claims', 'one', claimId], queryFn: () => api.claim(claimId) });
  const c = q.data?.claim;
  const next = [...(NEXT[c?.status ?? ''] ?? [])];
  const [f, setF] = useState({ status: '', amount: '', claimNo: '', billId: '', actOn: '', note: '' });
  const set = (k: keyof typeof f) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  const money_ = f.status === 'PREAUTH_APPROVED' || f.status === 'SETTLED';
  const save = useAction(() => api.moveClaim(claimId, {
    status: f.status, amount: money_ ? Number(f.amount) : undefined, claimNo: f.claimNo || undefined, billId: f.billId || undefined, actOn: f.actOn || undefined,
    note: f.note || undefined, expectedVersion: c?.version ?? 0,
  }), { invalidate: [['claims']], success: 'Claim updated', onDone: onClose });
  if (!c) {
    return null;
  }
  const can = manage && next.length > 0;
  return (
    <FormDialog open title={`${c.patientName} · ${c.payerName}`} submitLabel={can ? 'Save' : 'Close'} onClose={onClose} onSubmit={() => (can ? save.mutate(undefined) : onClose())} busy={save.isPending} error={save.error ?? q.error} maxWidth="md">
      <KeyValue items={[['Treatment', c.treatment], ['Policy', c.policyNo], ['Claim number', c.claimNo], ['Bill', c.billNo], ['Asked', money(c.askedAmount)],
        ['Approved', c.approvedAmount != null ? money(c.approvedAmount) : undefined], ['Paid', c.settledAmount != null ? money(c.settledAmount) : undefined]]} />
      <Box>
        {(q.data?.events ?? []).map((e, i) => (
          <Typography key={i} variant="body2">
            {clock(e.at)} · <strong>{STATUS[e.status ?? '']}</strong>{e.amount != null ? ` · ${money(e.amount)}` : ''}{e.note ? ` · ${e.note}` : ''} · {e.byName}
          </Typography>
        ))}
      </Box>
      {can && (
        <>
          <TextField select label="What happened?" value={f.status} onChange={set('status')} required>
            {[...next, ...(next.includes(c.status ?? '') ? [] : [c.status ?? ''])].map((s) => <MenuItem key={s} value={s}>{s === c.status ? `Still: ${STATUS[s]}` : STATUS[s]}</MenuItem>)}
          </TextField>
          {money_ && <TextField label={f.status === 'SETTLED' ? 'Amount paid' : 'Amount approved'} value={f.amount} onChange={set('amount')} required slotProps={decimal} />}
          {f.status === 'SETTLED' && <Alert severity="info">Also collect this payment on the bill, with the payment type Insurance. The claim does not change the bill.</Alert>}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
            <TextField label="Claim number" value={f.claimNo} onChange={set('claimNo')} placeholder={c.claimNo ?? ''} />
            {!ENDED.includes(f.status) && <TextField label="Look again on" type="date" value={f.actOn} onChange={set('actOn')} slotProps={shrink} />}
          </Stack>
          {!c.billRef && <BillSelect patientId={c.patientId} value={f.billId} onChange={(billId) => setF({ ...f, billId })} />}
          <TextField label="Note" value={f.note} onChange={set('note')} multiline required={['QUERY', 'PREAUTH_REFUSED', 'REFUSED', 'CANCELLED'].includes(f.status)} />
        </>
      )}
    </FormDialog>
  );
}

function PayerDialog({ payer, onClose }: { payer?: api.PayerView; onClose: () => void }) {
  const [f, setF] = useState({ name: payer?.name ?? '', kind: payer?.kind ?? 'INSURER', contact: payer?.contact ?? '', status: payer?.status ?? 'ACTIVE' });
  const set = (k: keyof typeof f) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  const body = { name: f.name, kind: f.kind, contact: f.contact || undefined, status: f.status, expectedVersion: payer?.version };
  const save = useAction(() => (payer ? api.updatePayer(payer.id!, body) : api.createPayer(body)), { invalidate: [['payers']], success: 'Insurer saved', onDone: onClose });
  return (
    <FormDialog open title={payer ? payer.name ?? 'Insurer' : 'Add insurer'} submitLabel="Save" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error}>
      <TextField label="Name" value={f.name} onChange={set('name')} required autoFocus />
      <TextField select label="Type" value={f.kind} onChange={set('kind')}>{Object.entries(KIND).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}</TextField>
      <TextField label="Contact" value={f.contact} onChange={set('contact')} helperText="Phone, e-mail or web page for approvals" />
      {payer && <TextField select label="Status" value={f.status} onChange={set('status')}><MenuItem value="ACTIVE">In use</MenuItem><MenuItem value="RETIRED">Not used any more</MenuItem></TextField>}
    </FormDialog>
  );
}
