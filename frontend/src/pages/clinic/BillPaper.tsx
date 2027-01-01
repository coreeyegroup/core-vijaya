import { Alert, Box, Divider, Paper, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { useParams } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { ProblemAlert } from '../../components/ProblemAlert';
import { dateLabel, money } from './common';
import { Heading, INK, PrintBar } from './paper';

const sheet = { p: 4, maxWidth: 820, '@media print': { ...INK, maxWidth: 'none' } };

function Top({ left, right }: { left: Array<[string, ReactNode]>; right: Array<[string, ReactNode]> }) {
  const lines = (list: Array<[string, ReactNode]>) => list.map(([k, v]) => <Typography key={k} variant="body2">{k}: <strong>{v}</strong></Typography>);
  return <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2, my: 2 }}><Box>{lines(left)}</Box><Box sx={{ textAlign: 'right' }}>{lines(right)}</Box></Box>;
}

function Taxes({ rows }: { rows?: api.TaxRow[] }) {
  if (!(rows ?? []).some((r) => (r.gstRate ?? 0) > 0)) {
    return null;
  }
  return (
    <Table size="small" aria-label="GST" sx={{ mt: 2, breakInside: 'avoid' }}>
      <TableHead><TableRow><TableCell>GST rate</TableCell><TableCell align="right">Value without tax</TableCell><TableCell align="right">CGST</TableCell><TableCell align="right">SGST</TableCell><TableCell align="right">Total</TableCell></TableRow></TableHead>
      <TableBody>
        {(rows ?? []).map((r) => (
          <TableRow key={r.gstRate}>
            <TableCell>{(r.gstRate ?? 0) > 0 ? `${r.gstRate}%` : 'Exempt'}</TableCell>
            <TableCell align="right">{money(r.taxable)}</TableCell><TableCell align="right">{money(r.cgst)}</TableCell>
            <TableCell align="right">{money(r.sgst)}</TableCell><TableCell align="right">{money(r.total)}</TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}

const Signature = () => <Typography variant="body2" sx={{ mt: 6, textAlign: 'right' }}>Authorised signatory</Typography>;

/** The bill as it was issued. A later credit note is its own paper and is only mentioned here. */
export function BillPaper() {
  const { billId = '' } = useParams();
  const detail = useQuery({ queryKey: ['bill', billId], queryFn: () => api.bill(billId) });
  if (detail.error) {
    return <ProblemAlert error={detail.error} />;
  }
  const d = detail.data;
  const b = d?.bill;
  if (!d || !b) {
    return <Typography color="text.secondary">Loading…</Typography>;
  }
  const notes = (d.creditNotes ?? []).filter((n) => n.status === 'APPROVED');
  return (
    <>
      <PrintBar back={`/bills/${billId}`} label="Back to the bill" />
      {b.status !== 'PAID' && <Alert severity="info" sx={{ displayPrint: 'none', mb: 2, maxWidth: 820 }}>This bill is not fully paid. The paper shows the balance.</Alert>}
      <Paper sx={sheet}>
        <Heading centreId={b.centreId} legal />
        <Divider sx={{ my: 2 }} />
        <Typography variant="h2" component="h1" sx={{ textAlign: 'center' }}>{d.documentTitle}{b.status === 'CANCELLED' ? ' (cancelled)' : ''}</Typography>
        <Top left={[['Patient', b.patientName], ['Patient no.', b.patientUhid]]} right={[['No.', b.billNo], ['Date', dateLabel(b.billDate)]]} />
        <Table size="small" aria-label="Charges">
          <TableHead><TableRow><TableCell>Service</TableCell><TableCell>HSN/SAC</TableCell><TableCell align="right">Qty</TableCell><TableCell align="right">Rate</TableCell><TableCell align="right">GST</TableCell><TableCell align="right">Amount</TableCell></TableRow></TableHead>
          <TableBody>
            {(d.lines ?? []).map((l) => (
              <TableRow key={l.id} sx={{ breakInside: 'avoid' }}>
                <TableCell>{l.description}</TableCell><TableCell>{l.hsnSac ?? ''}</TableCell><TableCell align="right">{l.quantity}</TableCell>
                <TableCell align="right">{money(l.unitPrice)}</TableCell><TableCell align="right">{(l.gstRate ?? 0) > 0 ? `${l.gstRate}%` : '—'}</TableCell>
                <TableCell align="right">{money((l.amount ?? 0) + (l.taxAmount ?? 0))}</TableCell>
              </TableRow>
            ))}
            {(b.discountAmount ?? 0) > 0 && <TableRow><TableCell colSpan={5} align="right">Discount</TableCell><TableCell align="right">− {money(b.discountAmount)}</TableCell></TableRow>}
            <TableRow><TableCell colSpan={5} align="right"><strong>Total</strong></TableCell><TableCell align="right"><strong>{money((b.netAmount ?? 0) + (b.creditedAmount ?? 0))}</strong></TableCell></TableRow>
          </TableBody>
        </Table>
        <Taxes rows={d.taxes} />
        <Box sx={{ mt: 2 }}>
          {(d.payments ?? []).map((p) => (
            <Typography key={p.id} variant="body2">{p.refund ? 'Returned' : 'Received'} {dateLabel(p.businessDate)}: {money(Math.abs(p.amount ?? 0))}, {(p.mode ?? '').toLowerCase()}{p.reference ? `, ref. ${p.reference}` : ''}</Typography>
          ))}
          {notes.map((n) => <Typography key={n.id} variant="body2">Credit note {n.creditNoteNo} of {dateLabel(n.issueDate)}: {money(n.amount)}</Typography>)}
          {b.status === 'OPEN' && (b.balance ?? 0) > 0 && <Typography variant="body1"><strong>Balance to pay: {money(b.balance)}</strong></Typography>}
        </Box>
        <Signature />
      </Paper>
    </>
  );
}

export function CreditNotePaper() {
  const { creditNoteId = '' } = useParams();
  const note = useQuery({ queryKey: ['credit-note', creditNoteId], queryFn: () => api.creditNote(creditNoteId) });
  if (note.error) {
    return <ProblemAlert error={note.error} />;
  }
  const n = note.data?.creditNote;
  if (!n) {
    return <Typography color="text.secondary">Loading…</Typography>;
  }
  if (n.status !== 'APPROVED') {
    return <Alert severity="info">This refund is not approved, so there is no credit note to print.</Alert>;
  }
  return (
    <>
      <PrintBar back={`/bills/${n.billId}`} label="Back to the bill" />
      <Paper sx={sheet}>
        <Heading centreId={n.centreId} legal />
        <Divider sx={{ my: 2 }} />
        <Typography variant="h2" component="h1" sx={{ textAlign: 'center' }}>Credit note</Typography>
        <Top left={[['Patient', n.patientName], ['Patient no.', n.patientUhid]]}
          right={[['No.', n.creditNoteNo], ['Date', dateLabel(n.issueDate)], ['For bill', `${n.billNo} of ${dateLabel(n.billDate)}`]]} />
        <Typography variant="body1">Amount credited: <strong>{money(n.amount)}</strong></Typography>
        <Typography variant="body1">Reason: {n.reason}</Typography>
        <Taxes rows={note.data?.taxes} />
        <Signature />
      </Paper>
    </>
  );
}
