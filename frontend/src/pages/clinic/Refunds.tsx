import { Alert, Box, Button, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { ProblemAlert } from '../../components/ProblemAlert';
import { StatusChip } from '../../components/StatusChip';
import { dateLabel, money } from './common';

const KEYS = [['bill'], ['bills'], ['visit'], ['credit-notes'], ['collections'], ['day-close']];

/** Step 1: lower the bill. The money to return follows from what was paid. */
export function RequestRefundDialog({ bill, onClose }: { bill: api.BillView; onClose: () => void }) {
  const [amount, setAmount] = useState('');
  const [reason, setReason] = useState('');
  const back = Math.max(0, (bill.paidAmount ?? 0) - ((bill.netAmount ?? 0) - (Number(amount) || 0)));
  const action = useAction(() => api.requestCreditNote(bill.id!, { amount: Number(amount), reason, expectedVersion: bill.version ?? 0 }),
    { invalidate: KEYS, success: 'Refund requested; a manager must approve it', onDone: onClose });
  return (
    <FormDialog open title={`Request a refund · ${bill.billNo}`} submitLabel="Request" onClose={onClose} onSubmit={() => action.mutate(undefined)} busy={action.isPending} error={action.error}
      intro={<Typography variant="body2" color="text.secondary">Bill {money(bill.netAmount)}, paid {money(bill.paidAmount)}. Somebody else approves before money is returned.</Typography>}>
      <TextField label="Lower the bill by (₹)" type="number" value={amount} onChange={(e) => setAmount(e.target.value)} required autoFocus
        helperText="Write the value of what was not done. For the full bill, write the full amount." />
      {Number(amount) > 0 && Number(amount) <= (bill.netAmount ?? 0) && <Alert severity="info">Money to return to the patient: <strong>{money(back)}</strong></Alert>}
      <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} required placeholder="Test was not done" />
    </FormDialog>
  );
}

/** Step 2: a second person decides. */
export function DecideRefundDialog({ note, onClose }: { note: api.CreditNoteView; onClose: () => void }) {
  const [text, setText] = useState('');
  const decide = useAction((approve: boolean) => api.decideCreditNote(note.id!, { approve, note: text || undefined }),
    { invalidate: KEYS, success: (r) => (r.status === 'APPROVED' ? `Approved: credit note ${r.creditNoteNo}` : 'Refund rejected'), onDone: onClose });
  return (
    <FormDialog open title={`Refund on ${note.billNo}`} submitLabel="Approve" onClose={onClose} onSubmit={() => decide.mutate(true)} busy={decide.isPending} error={decide.error}
      intro={
        <Box>
          <Typography variant="body2">Lower the bill of {note.patientName} by <b>{money(note.amount)}</b></Typography>
          <Typography variant="body2" color="text.secondary">Requested by {note.requestedByName}: “{note.reason}”</Typography>
        </Box>
      }>
      <TextField label="Decision note" value={text} onChange={(e) => setText(e.target.value)} />
      <Button color="error" onClick={() => decide.mutate(false)} disabled={decide.isPending}>Reject instead</Button>
    </FormDialog>
  );
}

/** Step 3: the cashier hands the money back. */
export function GiveRefundDialog({ bill, onClose }: { bill: api.BillView; onClose: () => void }) {
  const due = -(bill.balance ?? 0);
  const [mode, setMode] = useState('CASH');
  const [amount, setAmount] = useState(due.toFixed(2));
  const [reference, setReference] = useState('');
  const action = useAction(() => api.giveRefund(bill.id!, { mode, amount: Number(amount), reference: reference || undefined, expectedVersion: bill.version ?? 0 }),
    { invalidate: KEYS, success: `Returned ${money(Number(amount))} to ${bill.patientName}`, onDone: onClose });
  return (
    <FormDialog open title={`Return money · ${bill.billNo}`} submitLabel="Money returned" onClose={onClose} onSubmit={() => action.mutate(undefined)} busy={action.isPending} error={action.error}
      intro={<Typography variant="body2" color="text.secondary">Save this only when the money is returned. It is taken off today’s collection.</Typography>}>
      <Stack direction="row" spacing={2}>
        <TextField select label="How" value={mode} onChange={(e) => setMode(e.target.value)}>
          <MenuItem value="CASH">Cash</MenuItem><MenuItem value="UPI">UPI</MenuItem><MenuItem value="CARD">Card</MenuItem>
          <MenuItem value="INSURANCE">Insurance / TPA</MenuItem><MenuItem value="CORPORATE">Corporate</MenuItem>
        </TextField>
        <TextField label="Amount (₹)" type="number" value={amount} onChange={(e) => setAmount(e.target.value)} required />
      </Stack>
      {mode !== 'CASH' && <TextField label="Reference" value={reference} onChange={(e) => setReference(e.target.value)} required />}
    </FormDialog>
  );
}

/** All refund requests of a branch: waiting first, then the last 90 days. */
export function RefundList({ centreId }: { centreId: string }) {
  const session = useSession();
  const navigate = useNavigate();
  const list = useQuery({ queryKey: ['credit-notes', centreId], queryFn: () => api.creditNotes(centreId) });
  const [deciding, setDeciding] = useState<api.CreditNoteView | undefined>();
  const rows = [...(list.data ?? [])].sort((a, b) => Number(b.status === 'REQUESTED') - Number(a.status === 'REQUESTED'));
  return (
    <>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>A refund is requested on the bill. You cannot approve a refund you requested yourself.</Typography>
      <ProblemAlert error={list.error} />
      <DataTable
        rows={rows}
        loading={list.isLoading}
        rowKey={(n) => n.id ?? ''}
        empty="No refunds in the last 90 days."
        onRowClick={(n) => navigate(`/bills/${n.billId}`)}
        columns={[
          { key: 'no', header: 'Credit note', render: (n) => n.creditNoteNo ?? '—', value: (n) => n.creditNoteNo },
          { key: 'bill', header: 'Bill', render: (n) => n.billNo, value: (n) => n.billNo },
          { key: 'patient', header: 'Patient', render: (n) => n.patientName, value: (n) => n.patientName },
          { key: 'amount', header: 'Amount', align: 'right', render: (n) => money(n.amount), value: (n) => n.amount },
          { key: 'reason', header: 'Reason', render: (n) => n.reason },
          { key: 'by', header: 'Requested by', render: (n) => n.requestedByName },
          { key: 'status', header: 'Status', render: (n) => <StatusChip status={n.status} />, value: (n) => n.status },
          {
            key: 'act', header: '', align: 'right',
            render: (n) => n.status === 'REQUESTED' && session.hasAtCentre('billing.discount.approve', centreId)
              ? n.requestedByName === session.me.displayName ? <Typography variant="caption">Your request</Typography>
                : <Button size="small" variant="contained" onClick={(e) => { e.stopPropagation(); setDeciding(n); }}>Decide…</Button>
              : n.status === 'APPROVED' ? <Button size="small" component={RouterLink} to={`/credit-notes/${n.id}/print`} onClick={(e) => e.stopPropagation()}>Print</Button> : null,
          },
        ]}
      />
      {deciding && <DecideRefundDialog note={deciding} onClose={() => setDeciding(undefined)} />}
    </>
  );
}

/** Credit notes of one bill. */
export function BillCreditNotes({ notes, onDecide }: { notes: api.CreditNoteView[]; onDecide: (n: api.CreditNoteView) => void }) {
  const session = useSession();
  return (
    <Stack spacing={1}>
      {notes.map((n) => (
        <Stack key={n.id} direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
          <StatusChip status={n.status} />
          <Typography variant="body2">{money(n.amount)} · {n.creditNoteNo ?? 'no number yet'}{n.issueDate ? ` · ${dateLabel(n.issueDate)}` : ''} · “{n.reason}” · {n.requestedByName}{n.decidedByName ? `, decided by ${n.decidedByName}` : ''}</Typography>
          {n.status === 'APPROVED' && <Button size="small" component={RouterLink} to={`/credit-notes/${n.id}/print`}>Print credit note</Button>}
          {n.status === 'REQUESTED' && n.requestedByName !== session.me.displayName && session.hasAtCentre('billing.discount.approve', n.centreId) && (
            <Button size="small" variant="contained" color="warning" onClick={() => onDecide(n)}>Decide refund…</Button>
          )}
        </Stack>
      ))}
    </Stack>
  );
}
