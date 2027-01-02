import { Alert, Box, Button, Checkbox, Chip, List, ListItem, Paper, Stack, Tab, Tabs, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { useWorkingCentre } from '../clinic/common';

/** The one-page guide of each job, practice tasks with test patients, and who is ready to work alone. */
export function Training() {
  const session = useSession();
  const { centreId, centreName } = useWorkingCentre();
  const manages = session.hasAtCentre('org.golive.manage', centreId);
  const lists = useQuery({ queryKey: ['checklists'], queryFn: () => api.checklists() });
  const mine = useQuery({ queryKey: ['training', 'mine'], queryFn: () => api.myTraining() });
  const jobs = (lists.data ?? []).filter((l) => l.scope === 'PERSON');
  const own = jobs.filter((j) => mine.data?.some((t) => t.checklistCode === j.code));
  const shown = own.length > 0 && !manages ? own : jobs;
  const [chosen, setChosen] = useState<string>();
  const tab = chosen ?? (own[0] ?? shown[0])?.code ?? 'BRANCH';
  const job = jobs.find((j) => j.code === tab);
  return (
    <>
      <PageHeader title="Training" subtitle="A one-page guide for each job, and tasks to practise with test patients" actions={job && <Button onClick={() => window.print()}>Print this guide</Button>} />
      <ProblemAlert error={lists.error ?? mine.error} />
      <Tabs value={tab} onChange={(_, t: string) => setChosen(t)} variant="scrollable" sx={{ mb: 2, displayPrint: 'none' }} aria-label="Job">
        {shown.map((j) => <Tab key={j.code} value={j.code} label={j.title} />)}
        {manages && <Tab value="BRANCH" label="Who is ready" />}
      </Tabs>
      {job && <Job job={job} personId={own.includes(job) ? mine.data?.[0]?.personId : undefined} />}
      {tab === 'BRANCH' && manages && centreId && <Branch centreId={centreId} centreName={centreName ?? ''} />}
    </>
  );
}

function Job({ job, personId }: { job: api.Checklist; personId?: string }) {
  const queries = useQueryClient();
  const key = ['marks', job.code, personId];
  const marks = useQuery({ queryKey: key, queryFn: () => api.checkMarks(job.code!, { personId }), enabled: !!personId });
  const tick = useMutation({
    mutationFn: (v: { itemCode: string; status: 'DONE' | 'OPEN' }) => api.setCheckMark(job.code!, { ...v, personId }),
    onSuccess: (data) => { queries.setQueryData(key, data); void queries.invalidateQueries({ queryKey: ['training'] }); },
  });
  const done = (code?: string) => !!marks.data?.some((m) => m.itemCode === code && m.status === 'DONE');
  const trained = marks.data?.find((m) => m.itemCode === 'TRAINED');
  return (
    <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '1fr 1fr' }, gap: 2, '@media print': { display: 'block' } }}>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h2" sx={{ mb: 1 }}>{job.title}: how to work</Typography>
        <Box component="ol" sx={{ pl: 3, '& li': { mb: 1, fontSize: 16 } }}>{(job.guide ?? []).map((g) => <li key={g}>{g}</li>)}</Box>
      </Paper>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h2" sx={{ mb: 1 }}>Practise</Typography>
        <Alert severity="info" sx={{ mb: 1, displayPrint: 'none' }}>Account menu at the top right, <strong>Practise with test patients</strong>. Then do each task and tick it here.</Alert>
        {trained && <Alert severity="success" sx={{ mb: 1 }}>Confirmed by {trained.byName}: ready to work alone.</Alert>}
        <ProblemAlert error={marks.error ?? tick.error} />
        <List dense>
          {(job.items ?? []).map((i) => (
            <ListItem key={i.code} disableGutters sx={{ alignItems: 'flex-start' }}>
              <Checkbox checked={done(i.code)} disabled={!personId || tick.isPending} slotProps={{ input: { 'aria-label': i.title } }} onChange={(e) => tick.mutate({ itemCode: i.code!, status: e.target.checked ? 'DONE' : 'OPEN' })} />
              <Box><Typography>{i.title}</Typography><Typography variant="body2" color="text.secondary">{i.how}</Typography></Box>
            </ListItem>
          ))}
        </List>
      </Paper>
    </Box>
  );
}

function Branch({ centreId, centreName }: { centreId: string; centreName: string }) {
  const queries = useQueryClient();
  const staff = useQuery({ queryKey: ['training', centreId], queryFn: () => api.branchTraining(centreId) });
  const confirm = useMutation({
    mutationFn: (t: api.Training) => api.setCheckMark(t.checklistCode!, { itemCode: 'TRAINED', status: t.trained ? 'OPEN' : 'DONE', personId: t.personId }),
    onSuccess: () => queries.invalidateQueries({ queryKey: ['training'] }),
  });
  const ready = staff.data?.filter((t) => t.trained).length ?? 0;
  return (
    <Stack spacing={1}>
      <Typography>{centreName}: {ready} of {staff.data?.length ?? 0} are ready. Confirm a person after you have seen them work with a test patient.</Typography>
      <ProblemAlert error={staff.error ?? confirm.error} />
      <DataTable rows={staff.data} loading={staff.isLoading} rowKey={(t) => `${t.personId}-${t.checklistCode}`} filterPlaceholder="Find a person" columns={[
        { key: 'name', header: 'Name', render: (t) => t.personName, value: (t) => t.personName }, { key: 'login', header: 'Login', render: (t) => (t.username ?? '').toUpperCase(), value: (t) => t.username },
        { key: 'job', header: 'Job', render: (t) => t.jobTitle, value: (t) => t.jobTitle }, { key: 'done', header: 'Tasks', render: (t) => `${t.done} of ${t.total}`, value: (t) => t.done },
        { key: 'ready', header: 'Ready', render: (t) => (t.trained ? <Chip size="small" color="success" label={`Confirmed by ${t.trainedByName}`} /> : 'Not yet'), value: (t) => (t.trained ? 1 : 0) },
        { key: 'act', header: '', render: (t) => <Button size="small" disabled={confirm.isPending} onClick={() => confirm.mutate(t)}>{t.trained ? 'Take back' : 'Confirm ready'}</Button> },
      ]} />
    </Stack>
  );
}
