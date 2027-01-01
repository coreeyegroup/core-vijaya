import { Button, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useSession } from '../../auth/session';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { Section } from '../../components/Section';
import { addDays, money, NeedPermission, todayIst } from './common';
import { toCsv } from './csv';

type Row = [string, (number | undefined)[], boolean];

function download(name: string, rows: Array<Array<string | number>>) {
  const url = URL.createObjectURL(new Blob([toCsv(rows)], { type: 'text/csv;charset=utf-8' }));
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  a.click();
  URL.revokeObjectURL(url);
}

/** Every branch the signed-in person manages, side by side with the total, and the GST summary. */
export function BranchReports() {
  const session = useSession();
  const [from, setFrom] = useState(`${todayIst().slice(0, 8)}01`);
  const [to, setTo] = useState(todayIst());
  const ok = session.hasAnywhere('billing.report.read');
  const report = useQuery({ queryKey: ['collections', 'branches', from, to], queryFn: () => api.branchReport({ from, to }), enabled: ok && !!from && !!to });
  const activity = useQuery({ queryKey: ['branch-activity', from, to], queryFn: () => api.branchActivity({ from, to }), enabled: session.hasAnywhere('opd.queue.read') && !!from && !!to });
  const branches = report.data?.branches ?? [];
  const gst = report.data?.gst ?? [];
  const act = (k: keyof api.BranchActivity) => branches.map((b) => activity.data?.find((a) => a.centreId === b.centreId)?.[k] as number | undefined);
  const val = (k: keyof api.BranchMoney) => branches.map((b) => b[k] as number | undefined);
  const rows: Row[] = [
    ...(activity.data ? [
      ['Visits', act('visits'), false], ['New consultations', act('newConsultations'), false], ['Surgeries done', act('surgeries'), false],
      ['Booked but did not come', act('noShows'), false],
    ] as Row[] : []),
    ['Bills', val('bills'), false], ['Billed', val('billed'), true], ['Discounts', val('discounts'), true], ['Credit notes', val('credits'), true],
    ['Collected', val('collected'), true], ['Returned to patients', val('refunded'), true], ['Still to collect (all open bills)', val('outstanding'), true],
  ];
  const sum = (x: (number | undefined)[]) => x.reduce<number>((a, b) => a + (b ?? 0), 0);
  const show = (n: number | undefined, isMoney: boolean) => (isMoney ? money(n) : (n ?? '—'));
  const save = () => download(`branches-${from}-to-${to}.csv`, [
    ['From', from, 'To', to], [],
    ['', ...branches.map((b) => b.centreName ?? ''), 'Total'], ...rows.map(([label, v]) => [label, ...v.map((x) => x ?? ''), sum(v)]), [],
    ['GST summary', 'GST rate', 'Value without tax', 'CGST', 'SGST', 'Total'],
    ...gst.map((g) => [g.centreName ?? '', `${g.gstRate}%`, g.taxable ?? 0, g.cgst ?? 0, g.sgst ?? 0, g.total ?? 0]),
  ]);
  return (
    <>
      <PageHeader title="Branch reports" subtitle="Your branches side by side" actions={<Button onClick={save} disabled={!report.data}>Download for Excel</Button>} />
      <NeedPermission ok={ok} what="access to reports">
        <Stack direction="row" sx={{ mb: 2, flexWrap: 'wrap', gap: 1 }}>
          <TextField label="From" type="date" value={from} onChange={(e) => setFrom(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} sx={{ width: 190 }} />
          <TextField label="To" type="date" value={to} onChange={(e) => setTo(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} sx={{ width: 190 }} />
          <Button onClick={() => { setFrom(todayIst()); setTo(todayIst()); }}>Today</Button>
          <Button onClick={() => { setFrom(addDays(todayIst(), -6)); setTo(todayIst()); }}>Last 7 days</Button>
          <Button onClick={() => { setFrom(`${todayIst().slice(0, 8)}01`); setTo(todayIst()); }}>This month</Button>
        </Stack>
        <ProblemAlert error={report.error ?? activity.error} />
        <Paper sx={{ overflowX: 'auto', mb: 3 }}>
          <Table size="small" aria-label="Branches side by side">
            <TableHead><TableRow><TableCell />{branches.map((b) => <TableCell key={b.centreId} align="right">{b.centreName}</TableCell>)}{branches.length > 1 && <TableCell align="right">Total</TableCell>}</TableRow></TableHead>
            <TableBody>
              {rows.map(([label, v, isMoney]) => (
                <TableRow key={label}>
                  <TableCell component="th" scope="row">{label}</TableCell>
                  {v.map((n, i) => <TableCell key={branches[i]?.centreId} align="right">{show(n, isMoney)}</TableCell>)}
                  {branches.length > 1 && <TableCell align="right" sx={{ fontWeight: 600 }}>{show(sum(v), isMoney)}</TableCell>}
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Paper>
        <Section title="GST summary" description="By bill date, after discounts and credit notes. For your accountant to check before filing.">
          <Paper sx={{ overflowX: 'auto' }}>
            <Table size="small" aria-label="GST summary">
              <TableHead><TableRow><TableCell>Branch</TableCell><TableCell>GST rate</TableCell><TableCell align="right">Value without tax</TableCell><TableCell align="right">CGST</TableCell><TableCell align="right">SGST</TableCell><TableCell align="right">Total</TableCell></TableRow></TableHead>
              <TableBody>
                {gst.length === 0 && <TableRow><TableCell colSpan={6}><Typography variant="body2" color="text.secondary">No bills in this period.</Typography></TableCell></TableRow>}
                {gst.map((g) => (
                  <TableRow key={`${g.centreId}-${g.gstRate}`}>
                    <TableCell>{g.centreName}</TableCell><TableCell>{(g.gstRate ?? 0) > 0 ? `${g.gstRate}%` : 'Exempt'}</TableCell>
                    <TableCell align="right">{money(g.taxable)}</TableCell><TableCell align="right">{money(g.cgst)}</TableCell><TableCell align="right">{money(g.sgst)}</TableCell><TableCell align="right">{money(g.total)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </Paper>
        </Section>
      </NeedPermission>
    </>
  );
}
