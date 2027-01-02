import { Alert, Box, Button, Checkbox, Chip, FormControlLabel, MenuItem, Paper, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { Section } from '../../components/Section';
import { dateLabel, hhmm, todayIst, useWorkingCentre } from '../clinic/common';

const when = (t?: string) => (t ? new Date(t).toLocaleString('en-IN', { timeZone: 'Asia/Kolkata', dateStyle: 'medium', timeStyle: 'short' }) : '');
const STATE: Record<string, { label: string; color: 'success' | 'error' | 'warning' }> = { OK: { label: 'Ready', color: 'success' }, MISSING: { label: 'Missing', color: 'error' }, LOOK: { label: 'Please look', color: 'warning' } };
const URGENCY: Record<string, { label: string; color: 'error' | 'warning' | 'default' }> = {
  STOPS_WORK: { label: 'Stops work', color: 'error' }, SLOWS_WORK: { label: 'Slows work', color: 'warning' }, WISH: { label: 'Wish', color: 'default' },
};

/** What a branch needs before it opens, the list for each day, the problem list, and the two branches together. */
export function Opening() {
  const session = useSession();
  const { centreId, centreName } = useWorkingCentre();
  const [params, setParams] = useSearchParams();
  const manages = session.hasAtCentre('org.golive.manage', centreId);
  const tabs: [string, string][] = [...(manages ? [['ready', 'Ready to open'], ['daily', 'Every day']] as [string, string][] : []), ['problems', 'Problems'],
    ...(manages ? [['test', 'Test list'], ['branches', 'Both branches']] as [string, string][] : [])];
  const tab = tabs.find(([k]) => k === params.get('tab'))?.[0] ?? tabs[0]![0];
  const [day, setDay] = useState(todayIst());
  return (
    <>
      <PageHeader title="Opening and problems" subtitle={centreName} />
      <Tabs value={tab} onChange={(_, t: string) => setParams({ tab: t })} variant="scrollable" sx={{ mb: 2, displayPrint: 'none' }} aria-label="Opening">
        {tabs.map(([k, label]) => <Tab key={k} value={k} label={label} />)}
      </Tabs>
      {!centreId ? <Alert severity="info">Choose a working centre in the top bar.</Alert> : (
        <>
          {tab === 'ready' && <Ready centreId={centreId} />}
          {tab === 'daily' && (
            <>
              <TextField type="date" label="Day" value={day} onChange={(e) => setDay(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} sx={{ mb: 2, width: 190 }} />
              {day && <Ticks key={`${centreId}${day}`} code="DAILY" where={{ centreId, day }} />}
            </>
          )}
          {tab === 'problems' && <Problems centreId={centreId} manages={manages} />}
          {tab === 'test' && <Ticks code="ACCEPTANCE" where={{}} intro="Use test patients. Tick what works; write a note where it does not." />}
          {tab === 'branches' && <Together centreId={centreId} />}
        </>
      )}
    </>
  );
}

function Ready({ centreId }: { centreId: string }) {
  const checks = useQuery({ queryKey: ['readiness', centreId], queryFn: () => api.readiness(centreId) });
  const missing = checks.data?.filter((c) => c.state === 'MISSING').length;
  return (
    <>
      <ProblemAlert error={checks.error} />
      {checks.data && <Alert severity={missing ? 'warning' : 'success'} sx={{ mb: 2 }}>{missing ? `${missing} things are missing. You can still open: nothing is blocked.` : 'Nothing is missing in the program. Go through the list below as well.'}</Alert>}
      <Section title="Checked by the program">
        <DataTable rows={checks.data} loading={checks.isLoading} rowKey={(c) => c.code!} columns={[
          { key: 'state', header: '', width: 130, render: (c) => <Chip size="small" color={STATE[c.state!]?.color} label={STATE[c.state!]?.label} /> },
          { key: 'title', header: 'What', render: (c) => c.title }, { key: 'detail', header: 'Now', render: (c) => c.detail },
          { key: 'link', header: '', render: (c) => c.state !== 'OK' && <Button size="small" component={RouterLink} to={c.code === 'PROBLEMS' ? '/opening?tab=problems' : c.link!}>Open</Button> },
        ]} />
      </Section>
      <Ticks key={centreId} code="READY" where={{ centreId }} />
    </>
  );
}

function Ticks({ code, where, intro }: { code: string; where: { centreId?: string; day?: string }; intro?: string }) {
  const queries = useQueryClient();
  const key = ['marks', code, where.centreId, where.day];
  const lists = useQuery({ queryKey: ['checklists'], queryFn: () => api.checklists() });
  const marks = useQuery({ queryKey: key, queryFn: () => api.checkMarks(code, where) });
  const [wrong, setWrong] = useState<api.ChecklistItem>();
  const [note, setNote] = useState('');
  const set = useMutation({
    mutationFn: (v: { itemCode: string; status: 'DONE' | 'PROBLEM' | 'OPEN'; note?: string }) => api.setCheckMark(code, { ...v, ...where }),
    onSuccess: (data) => { queries.setQueryData(key, data); setWrong(undefined); setNote(''); },
  });
  const list = lists.data?.find((l) => l.code === code);
  const items = list?.items ?? [];
  const of = (c?: string) => marks.data?.find((m) => m.itemCode === c);
  return (
    <>
      {intro && <Typography sx={{ mb: 1 }}>{intro}</Typography>}
      <Typography sx={{ mb: 1 }}>{items.filter((i) => of(i.code)?.status === 'DONE').length} of {items.length} done</Typography>
      <ProblemAlert error={lists.error ?? marks.error ?? (wrong ? undefined : set.error)} />
      {[...new Set(items.map((i) => i.section))].map((section) => (
        <Section key={section} title={section ?? ''}>
          <Paper>
            {items.filter((i) => i.section === section).map((i) => {
              const m = of(i.code);
              return (
                <Box key={i.code} sx={{ display: 'flex', alignItems: 'flex-start', gap: 1, p: 1, borderBottom: 1, borderColor: 'divider', flexWrap: 'wrap' }}>
                  <Checkbox checked={m?.status === 'DONE'} disabled={set.isPending} slotProps={{ input: { 'aria-label': i.title } }} onChange={(e) => set.mutate({ itemCode: i.code!, status: e.target.checked ? 'DONE' : 'OPEN' })} />
                  <Box sx={{ flex: 1, minWidth: 220 }}>
                    <Typography>{i.title}</Typography>
                    {i.how && <Typography variant="body2" color="text.secondary">{i.how}</Typography>}
                    {m?.status === 'PROBLEM' && <Typography variant="body2" color="error">{m.note}</Typography>}
                    {m && <Typography variant="body2" color="text.secondary">{m.byName}, {when(m.markedAt)}</Typography>}
                  </Box>
                  <Button size="small" color="inherit" onClick={() => { set.reset(); setNote(m?.note ?? ''); setWrong(i); }}>Does not work…</Button>
                </Box>
              );
            })}
          </Paper>
        </Section>
      ))}
      {wrong && (
        <FormDialog open title={wrong.title ?? ''} submitLabel="Save note" busy={set.isPending} error={set.error} onClose={() => setWrong(undefined)} onSubmit={() => set.mutate({ itemCode: wrong.code!, status: 'PROBLEM', note })}>
          <TextField label="What is wrong?" required multiline minRows={2} value={note} onChange={(e) => setNote(e.target.value)} />
        </FormDialog>
      )}
    </>
  );
}

function Problems({ centreId, manages }: { centreId: string; manages: boolean }) {
  const queries = useQueryClient();
  const problems = useQuery({ queryKey: ['problems', centreId], queryFn: () => api.problems(centreId) });
  const [adding, setAdding] = useState(false);
  const [closing, setClosing] = useState<api.ProblemView>();
  const [f, setF] = useState({ title: '', details: '', urgency: 'SLOWS_WORK' });
  const [answer, setAnswer] = useState('');
  const done = () => { setAdding(false); setClosing(undefined); setAnswer(''); setF({ title: '', details: '', urgency: 'SLOWS_WORK' }); void queries.invalidateQueries({ queryKey: ['problems'] }); void queries.invalidateQueries({ queryKey: ['readiness'] }); };
  const report = useMutation({ mutationFn: () => api.reportProblem(centreId, f as api.ReportProblem), onSuccess: done });
  const close = useMutation({ mutationFn: () => api.closeProblem(closing!.id!, { answer }), onSuccess: done });
  return (
    <Section title="Problems and wishes" description="Everybody can write here. Something that stops work: also call."
      actions={<Button variant="contained" onClick={() => { report.reset(); setAdding(true); }}>Report a problem</Button>}>
      <ProblemAlert error={problems.error} />
      <DataTable rows={problems.data} loading={problems.isLoading} empty="No problem reported." rowKey={(p) => p.id!} filterPlaceholder="Find a problem" columns={[
        { key: 'u', header: '', width: 130, render: (p) => (p.status === 'OPEN' ? <Chip size="small" color={URGENCY[p.urgency!]?.color} label={URGENCY[p.urgency!]?.label} /> : <Chip size="small" color="success" label="Solved" />) },
        { key: 'title', header: 'What', render: (p) => <><Typography>{p.title}</Typography>{p.details && <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'pre-line' }}>{p.details}</Typography>}{p.answer && <Typography variant="body2">Answer: {p.answer}</Typography>}</>, value: (p) => `${p.title} ${p.details ?? ''}` },
        { key: 'by', header: 'Reported', render: (p) => <>{p.reportedByName}<br />{when(p.reportedAt)}</> },
        { key: 'act', header: '', render: (p) => manages && p.status === 'OPEN' && <Button size="small" onClick={() => { close.reset(); setClosing(p); }}>Solved…</Button> },
      ]} />
      {adding && (
        <FormDialog open title="Report a problem" submitLabel="Report" busy={report.isPending} error={report.error} onClose={() => setAdding(false)} onSubmit={() => report.mutate()}
          intro={<Alert severity="info">Do not write names or illnesses of patients. The patient number or token is enough.</Alert>}>
          <TextField label="What does not work?" required value={f.title} onChange={(e) => setF({ ...f, title: e.target.value })} slotProps={{ htmlInput: { maxLength: 200 } }} />
          <TextField select label="How bad is it?" value={f.urgency} onChange={(e) => setF({ ...f, urgency: e.target.value })}>
            <MenuItem value="STOPS_WORK">It stops our work</MenuItem><MenuItem value="SLOWS_WORK">It slows us down</MenuItem><MenuItem value="WISH">It is a wish</MenuItem>
          </TextField>
          <TextField label="What did you do, and what happened?" multiline minRows={3} value={f.details} onChange={(e) => setF({ ...f, details: e.target.value })} slotProps={{ htmlInput: { maxLength: 2000 } }} />
        </FormDialog>
      )}
      {closing && (
        <FormDialog open title={closing.title ?? ''} submitLabel="Solved" busy={close.isPending} error={close.error} onClose={() => setClosing(undefined)} onSubmit={() => close.mutate()}>
          <TextField label="Answer for everybody" required multiline minRows={2} value={answer} onChange={(e) => setAnswer(e.target.value)} />
        </FormDialog>
      )}
    </Section>
  );
}

function Together({ centreId }: { centreId: string }) {
  const session = useSession();
  const queries = useQueryClient();
  const both = useQuery({ queryKey: ['branches-together'], queryFn: () => api.branchesTogether() });
  const others = (session.me.centres ?? []).filter((c) => c.centreId !== centreId);
  const here = session.me.centres?.find((c) => c.centreId === centreId)?.name;
  const [from, setFrom] = useState(others[0]?.centreId ?? '');
  const [prices, setPrices] = useState(true);
  const [asking, setAsking] = useState(false);
  const copy = useMutation({ mutationFn: () => api.copySettings(centreId, { fromCentreId: from, prices }), onSettled: () => queries.invalidateQueries() });
  return (
    <>
      <Section title="Make this branch work like the other" description="Copies when the fee is collected, print sizes, the sign-out time and, if you want, the price list. Name, address, GST number and staff are never copied.">
        {others.length === 0 || !session.hasAtCentre('org.centre.configure', centreId) ? <Typography color="text.secondary">For an administrator of both branches.</Typography> : (
          <Stack direction="row" sx={{ gap: 2, flexWrap: 'wrap', alignItems: 'center' }}>
            <TextField select label="Copy from" value={from} onChange={(e) => setFrom(e.target.value)} sx={{ minWidth: 280 }}>{others.map((c) => <MenuItem key={c.centreId} value={c.centreId}>{c.name}</MenuItem>)}</TextField>
            <FormControlLabel control={<Checkbox checked={prices} onChange={(e) => setPrices(e.target.checked)} />} label="Also the price list" />
            <Button variant="outlined" onClick={() => { copy.reset(); setAsking(true); }}>Copy…</Button>
          </Stack>
        )}
      </Section>
      {asking && (
        <FormDialog open title={`Change ${here}?`} submitLabel={copy.data ? 'Done' : 'Copy'} busy={copy.isPending} error={copy.error} onClose={() => setAsking(false)} onSubmit={() => (copy.data ? setAsking(false) : copy.mutate())}>
          {copy.data
            ? <Alert severity={copy.data.problems?.length ? 'warning' : 'success'}>Settings copied. {copy.data.pricesSaved} prices saved, {copy.data.pricesSame} were the same.{(copy.data.problems ?? []).map((p) => <div key={p}>{p}</div>)}</Alert>
            : <Typography>{here} gets the settings{prices ? ' and prices' : ''} of {others.find((c) => c.centreId === from)?.name}. {prices && 'Prices can be taken back under Data from Excel, Earlier files.'}</Typography>}
        </FormDialog>
      )}
      <ProblemAlert error={both.error} />
      {both.data && (
        <>
          <Section title="Patients"><Typography>{both.data.patientsSeenAtBoth} patients were seen at both branches. {both.data.possibleDuplicates ? `${both.data.possibleDuplicates} people may be registered twice: open the patient and press Join duplicate.` : 'No possible double registration.'}</Typography></Section>
          <Section title="Doctors booked at both branches within one hour">
            <DataTable rows={both.data.clashes} empty="None." rowKey={(c) => `${c.doctorName}${c.date}${c.firstTime}${c.secondTime}`} columns={[
              { key: 'd', header: 'Doctor', render: (c) => c.doctorName }, { key: 'day', header: 'Day', render: (c) => dateLabel(c.date) },
              { key: 'a', header: 'First', render: (c) => `${hhmm(c.firstTime)} ${c.firstCentre}` }, { key: 'b', header: 'Second', render: (c) => `${hhmm(c.secondTime)} ${c.secondCentre}` },
            ]} />
          </Section>
          <Section title="People with more than one branch or job">
            <DataTable rows={both.data.staff} empty="Nobody." rowKey={(s) => s.username!} columns={[
              { key: 'n', header: 'Name', render: (s) => s.name }, { key: 'l', header: 'Login', render: (s) => (s.username ?? '').toUpperCase() }, { key: 'j', header: 'Jobs', render: (s) => (s.jobs ?? []).join('; ') },
            ]} />
          </Section>
        </>
      )}
    </>
  );
}
