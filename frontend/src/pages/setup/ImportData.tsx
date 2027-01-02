import { Alert, Box, Button, Checkbox, Chip, FormControlLabel, LinearProgress, MenuItem, Paper, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { Section } from '../../components/Section';
import { NeedPermission } from '../clinic/common';
import { downloadSheet, findHeadings, readCells, toRows } from './sheet';

const RIGHT: Record<string, string> = { PRICES: 'billing.tariff.manage', STAFF: 'iam.assignment.request', PATIENTS: 'patient.import' };
const PART = 500;
const STATUS: Record<string, { label: string; color: 'success' | 'info' | 'default' | 'warning' | 'error' }> = {
  NEW: { label: 'New', color: 'success' }, CHANGE: { label: 'Change', color: 'info' }, SAME: { label: 'No change', color: 'default' },
  SKIP: { label: 'Already here', color: 'default' }, ERROR: { label: 'Not right', color: 'error' },
};

/** Prices, staff and old patients from an Excel file: choose, check, save, and take back. */
export function ImportData() {
  const session = useSession();
  const kinds = Object.keys(RIGHT).filter((k) => session.hasAnywhere(RIGHT[k]!));
  const [kind, setKind] = useState(kinds[0] ?? 'PRICES');
  const templates = useQuery({ queryKey: ['import-templates'], queryFn: () => api.importTemplates(), enabled: kinds.length > 0 });
  const template = templates.data?.find((t) => t.kind === kind);
  return (
    <>
      <PageHeader title="Data from Excel" subtitle="Price list, staff and old patients. Nothing is saved before you have seen the check." />
      <NeedPermission ok={kinds.length > 0} what="the right to bring in lists">
        <Tabs value={kind} onChange={(_, k: string) => setKind(k)} sx={{ mb: 2 }} aria-label="What to bring in">
          {kinds.map((k) => <Tab key={k} value={k} label={templates.data?.find((t) => t.kind === k)?.name ?? k} />)}
        </Tabs>
        <ProblemAlert error={templates.error} />
        {template && <ImportOne key={kind} template={template} />}
        <Earlier names={Object.fromEntries((templates.data ?? []).map((t) => [t.kind!, t.name!]))} />
      </NeedPermission>
    </>
  );
}

function ImportOne({ template }: { template: api.ImportTemplate }) {
  const session = useSession();
  const queries = useQueryClient();
  const kind = template.kind!;
  const columns = template.columns ?? [];
  const branches = (session.me.centres ?? []).filter((c) => (c.permissions ?? []).includes(RIGHT[kind]!));
  const [centres, setCentres] = useState<string[]>(branches.length && kind !== 'PRICES' ? [branches[0]!.centreId!] : branches.map((c) => c.centreId!));
  const [file, setFile] = useState<{ name: string; cells: string[][]; line: number; map: Record<string, number> }>();
  const [problem, setProblem] = useState<string>();
  const [progress, setProgress] = useState<[number, number]>();
  const [onlyErrors, setOnlyErrors] = useState(false);
  const rows = file ? toRows(file.cells, file.line, file.map) : [];
  const missing = file ? columns.filter((c) => c.required && (file.map[c.key!] ?? -1) < 0) : [];

  const parts = async <R,>(call: (rows: api.ImportRow[]) => Promise<R>): Promise<R[]> => {
    const out: R[] = [];
    try {
      for (let i = 0; i < rows.length; i += PART) {
        setProgress([i, rows.length]);
        out.push(await call(rows.slice(i, i + PART)));
      }
    } finally {
      setProgress(undefined);
    }
    return out;
  };
  const check = useMutation({ mutationFn: async () => (await parts((part) => api.checkImport({ kind, centreIds: centres, rows: part }))).flat() });
  const save = useMutation({
    mutationFn: async () => {
      let batchId: string | undefined;
      const done = await parts(async (part) => {
        const d = await api.runImport({ kind, centreIds: centres, rows: part, fileName: file!.name.slice(0, 200), batchId });
        batchId = d.batchId;
        return d;
      });
      return { rows: done.flatMap((d) => d.rows ?? []), logins: done.flatMap((d) => d.logins ?? []) };
    },
    onSettled: () => queries.invalidateQueries(),
  });
  const choose = async (f: File | undefined) => {
    check.reset(); save.reset(); setProblem(undefined); setFile(undefined);
    if (!f) return;
    try {
      const cells = await readCells(f);
      const h = findHeadings(cells, columns);
      setFile({ name: f.name, cells, ...h });
    } catch (e) {
      setProblem(e instanceof Error && e.message.startsWith('Choose') ? e.message : 'This file could not be read. Open it in Excel, save it as .xlsx and try again.');
    }
  };
  const result = save.data?.rows ?? check.data;
  const number = (s: string) => (result ?? []).filter((r) => r.status === s).length;
  const good = number('NEW') + number('CHANGE');

  return (
    <Stack spacing={2} sx={{ mb: 4 }}>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h3" sx={{ mb: 1 }}>1. Fill the list</Typography>
        <Typography variant="body2" sx={{ mb: 1 }}>
          Download the template and fill it, or use your own Excel file: the headings are recognised. Needed: {columns.filter((c) => c.required).map((c) => c.label).join(', ')}.
          {kind === 'STAFF' && ' Branch: VJN, NDH or both. One person is one line.'}
          {kind === 'PATIENTS' && ' The old file number lets reception find the patient later.'}
        </Typography>
        <Button onClick={() => void downloadSheet(`${kind.toLowerCase()}-template.xlsx`, [columns.map((c) => c.label!), columns.map((c) => c.example ?? '')])}>Download template</Button>
      </Paper>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h3" sx={{ mb: 1 }}>2. Choose the file</Typography>
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 2, alignItems: 'center' }}>
          {kind === 'PATIENTS' && (
            <TextField select label="Branch of these patients" value={centres[0] ?? ''} onChange={(e) => { setCentres([e.target.value]); check.reset(); save.reset(); }} sx={{ minWidth: 280 }}>
              {branches.map((b) => <MenuItem key={b.centreId} value={b.centreId}>{b.name}</MenuItem>)}
            </TextField>
          )}
          {kind === 'PRICES' && branches.map((b) => (
            <FormControlLabel key={b.centreId} label={b.name} control={<Checkbox checked={centres.includes(b.centreId!)}
              onChange={(e) => { setCentres((c) => (e.target.checked ? [...c, b.centreId!] : c.filter((x) => x !== b.centreId))); check.reset(); save.reset(); }} />} />
          ))}
          <Button component="label" variant="outlined">Choose file…
            <input type="file" hidden accept=".xlsx,.csv" aria-label="Excel file" onChange={(e) => { void choose(e.target.files?.[0]); e.target.value = ''; }} />
          </Button>
          {file && <Typography>{file.name}: {rows.length} lines</Typography>}
        </Stack>
        {problem && <Alert severity="error" sx={{ mt: 2 }}>{problem}</Alert>}
        {file && (
          <>
            <Typography variant="body2" sx={{ mt: 2, mb: 1 }}>Which column of your file is which? Correct it if something is wrong.</Typography>
            <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))', gap: 1 }}>
              {columns.map((c) => (
                <TextField key={c.key} select label={`${c.label}${c.required ? ' (needed)' : ''}`} value={file.map[c.key!] ?? -1} error={missing.includes(c)}
                  onChange={(e) => { setFile({ ...file, map: { ...file.map, [c.key!]: Number(e.target.value) } }); check.reset(); save.reset(); }}>
                  <MenuItem value={-1}>Not in the file</MenuItem>
                  {(file.cells[file.line] ?? []).map((h, i) => <MenuItem key={i} value={i}>{h || `Column ${i + 1}`}</MenuItem>)}
                </TextField>
              ))}
            </Box>
            <Button variant="contained" sx={{ mt: 2 }} disabled={missing.length > 0 || rows.length === 0 || centres.length === 0 || check.isPending || save.isPending || !!save.data} onClick={() => check.mutate()}>
              Check the file
            </Button>
          </>
        )}
      </Paper>
      {progress && <Box role="status"><Typography variant="body2">{progress[0]} of {progress[1]} lines</Typography><LinearProgress variant="determinate" value={(100 * progress[0]) / progress[1]} /></Box>}
      <ProblemAlert error={check.error ?? save.error} />
      {result && (
        <Paper sx={{ p: 2 }}>
          <Typography variant="h3" sx={{ mb: 1 }}>{save.data ? 'Saved' : '3. Look at the check, then save'}</Typography>
          <Stack direction="row" sx={{ gap: 1, flexWrap: 'wrap', mb: 2, alignItems: 'center' }}>
            {Object.entries(STATUS).filter(([k]) => number(k) > 0).map(([k, s]) => <Chip key={k} color={s.color} label={`${s.label}: ${number(k)}`} />)}
            <FormControlLabel control={<Checkbox checked={onlyErrors} onChange={(e) => setOnlyErrors(e.target.checked)} />} label="Show only lines that are not right" />
          </Stack>
          {!save.data && (
            <>
              {number('ERROR') > 0 && <Alert severity="warning" sx={{ mb: 2 }}>Lines that are not right are left out. Correct them in Excel and bring in the file again later: the others are not added twice.</Alert>}
              <Button variant="contained" disabled={good === 0 || save.isPending} onClick={() => save.mutate()} sx={{ mb: 2 }}>{save.isPending ? 'Saving…' : `Save ${good} lines`}</Button>
            </>
          )}
          <DataTable rows={result.filter((r) => !onlyErrors || r.status === 'ERROR').slice(0, 1000)} rowKey={(r) => `${r.line}-${r.label}`} filterPlaceholder="Filter these lines" columns={[
            { key: 'line', header: 'Line', width: 70, render: (r) => r.line, value: (r) => r.line },
            { key: 'label', header: 'Name', render: (r) => r.label, value: (r) => r.label },
            { key: 'status', header: 'Result', width: 140, render: (r) => <Chip size="small" color={STATUS[r.status!]?.color} label={STATUS[r.status!]?.label} />, value: (r) => STATUS[r.status!]?.label },
            { key: 'message', header: 'Note', render: (r) => r.message ?? '', value: (r) => r.message },
          ]} />
          {result.length > 1000 && <Typography variant="body2" sx={{ mt: 1 }}>The first 1000 lines are shown; the numbers above count all.</Typography>}
        </Paper>
      )}
      {save.data && save.data.logins.length > 0 && <Logins logins={save.data.logins} />}
    </Stack>
  );
}

function Logins({ logins }: { logins: api.ImportedLogin[] }) {
  return (
    <Alert severity="warning">
      <strong>First passwords, shown only now.</strong> Save or print them, give each person their own line, then delete the file.
      <Box component="table" sx={{ my: 1, '& td': { pr: 3, py: 0.25 } }}><tbody>
        {logins.map((l) => <tr key={l.username}><td>{l.name}</td><td><strong>{(l.username ?? '').toUpperCase()}</strong></td><td><code>{l.temporaryPassword}</code></td></tr>)}
      </tbody></Box>
      <Button size="small" onClick={() => void downloadSheet('first-passwords.xlsx', [['Name', 'Login', 'First password'], ...logins.map((l) => [l.name ?? '', (l.username ?? '').toUpperCase(), l.temporaryPassword ?? ''])])}>Save as Excel</Button>
    </Alert>
  );
}

function Earlier({ names }: { names: Record<string, string> }) {
  const queries = useQueryClient();
  const batches = useQuery({ queryKey: ['imports'], queryFn: () => api.importBatches() });
  const [undoing, setUndoing] = useState<api.ImportBatchView>();
  const undo = useMutation({ mutationFn: (id: string) => api.undoImport(id), onSettled: () => queries.invalidateQueries() });
  const when = (t?: string) => (t ? new Date(t).toLocaleString('en-IN', { timeZone: 'Asia/Kolkata', dateStyle: 'medium', timeStyle: 'short' }) : '');
  return (
    <Section title="Earlier files">
      <ProblemAlert error={batches.error} />
      <DataTable rows={batches.data} loading={batches.isLoading} empty="No file yet." rowKey={(b) => b.id!} columns={[
        { key: 'when', header: 'When', render: (b) => when(b.createdAt) }, { key: 'kind', header: 'List', render: (b) => names[b.kind!] ?? b.kind },
        { key: 'file', header: 'File', render: (b) => b.fileName }, { key: 'centre', header: 'Branch', render: (b) => b.centreNames },
        { key: 'n', header: 'Lines', render: (b) => `${b.created} new${b.changed ? `, ${b.changed} changed` : ''}` }, { key: 'by', header: 'By', render: (b) => b.byName },
        { key: 'undo', header: '', render: (b) => (b.undoneAt ? `Taken back ${when(b.undoneAt)}` : <Button size="small" onClick={() => { undo.reset(); setUndoing(b); }}>Take back…</Button>) },
      ]} />
      {undoing && (
        <FormDialog open title="Take this file back" submitLabel={undo.data ? 'Done' : 'Take back'} busy={undo.isPending} error={undo.error} onClose={() => setUndoing(undefined)}
          onSubmit={() => (undo.data ? setUndoing(undefined) : undo.mutate(undoing.id!))}>
          {undo.data ? (
            <Alert severity={undo.data.kept?.length ? 'warning' : 'success'}>
              {undo.data.undone} lines taken back.{undo.data.kept?.length ? ` ${undo.data.kept.length} stay:` : ''}
              {(undo.data.kept ?? []).slice(0, 20).map((k) => <div key={k}>{k}</div>)}
            </Alert>
          ) : (
            <Typography>
              {undoing.fileName}: {undoing.kind === 'PRICES' ? 'new prices are retired and changed prices go back.' : undoing.kind === 'STAFF' ? 'the new logins are closed.' : 'the new patients are removed.'} Lines that were used or changed since stay.
            </Typography>
          )}
        </FormDialog>
      )}
    </Section>
  );
}
