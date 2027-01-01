import { Alert, Box, Button, Divider, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Link as RouterLink, useParams } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { ProblemAlert } from '../../components/ProblemAlert';
import { centreAddress, useCentreProfile } from '../centreProfile';
import { ageSex, clock, dateLabel, eyeLabel } from './common';
import { parseMedicines } from './MedicineEditor';
import { useVisitChart } from './VisitChart';

/** Black on white also for somebody who works in dark mode. */
const INK = { border: 0, p: 0, '&, & *': { color: 'common.black' } };

export type PrintKind = 'token' | 'prescription' | 'glasses' | 'summary';

const TITLES: Record<PrintKind, string> = { token: 'Token', prescription: 'Prescription', glasses: 'Glasses prescription', summary: 'Visit summary' };

const dioptre = (x?: number | null) => (x === undefined || x === null ? '—' : x === 0 ? 'Plano' : `${x > 0 ? '+' : ''}${x.toFixed(2)}`);

/** One printed paper of a visit, with the branch's own heading. */
export function PrintPage() {
  const { visitId = '', kind } = useParams();
  const k = kind && kind in TITLES ? (kind as PrintKind) : undefined;
  if (!k) {
    return <Alert severity="info">There is no such paper to print.</Alert>;
  }
  return k === 'prescription' || k === 'glasses' ? <PatientPaper visitId={visitId} kind={k} /> : <ChartPaper visitId={visitId} kind={k} />;
}

function PatientPaper({ visitId, kind }: { visitId: string; kind: 'prescription' | 'glasses' }) {
  const copy = useQuery({ queryKey: ['patient-copy', visitId], queryFn: () => api.patientCopy(visitId) });
  if (copy.error) {
    return <ProblemAlert error={copy.error} />;
  }
  const c = copy.data;
  if (!c?.visit) {
    return <Typography color="text.secondary">Loading…</Typography>;
  }
  return (
    <Sheet visit={c.visit} title={TITLES[kind]} signature={<Doctor c={c} />}>
      {kind === 'prescription' ? <Prescription c={c} /> : <Glasses r={c.refraction} />}
    </Sheet>
  );
}

function ChartPaper({ visitId, kind }: { visitId: string; kind: 'token' | 'summary' }) {
  const chart = useVisitChart(visitId);
  if (chart.error) {
    return <ProblemAlert error={chart.error} />;
  }
  const c = chart.data;
  const v = c?.visit;
  if (!c || !v) {
    return <Typography color="text.secondary">Loading…</Typography>;
  }
  if (kind === 'token') {
    return <Token v={v} />;
  }
  if (!c.clinicalVisible || !c.consultation) {
    return <Alert severity="info">{c.clinicalVisible ? 'The doctor has not written this visit yet.' : 'The visit summary is printed by clinical staff.'}</Alert>;
  }
  return (
    <Sheet visit={v} title={TITLES.summary} signature={<Doctor c={{ doctorName: c.consultation.consultantName, doctorTitle: c.consultation.consultantTitle, doctorQualification: c.consultation.consultantQualification, doctorRegistrationNo: c.consultation.consultantRegistrationNo }} />}>
      <Summary c={c} />
    </Sheet>
  );
}

function PrintBar({ visitId }: { visitId?: string }) {
  return (
    <Stack direction="row" spacing={1} sx={{ displayPrint: 'none', mb: 2 }}>
      <Button variant="contained" onClick={() => window.print()}>Print</Button>
      <Button component={RouterLink} to={`/visits/${visitId}`}>Back to the visit</Button>
    </Stack>
  );
}

/** The branch is the one where the visit happened, not the one the user works at. */
function Heading({ centreId, small }: { centreId?: string; small?: boolean }) {
  const p = useCentreProfile(centreId).data;
  if (!p) {
    return null;
  }
  const phones = [p.phone, p.mobile].filter(Boolean).join(', ');
  return (
    <Box sx={{ textAlign: 'center' }}>
      <Typography variant={small ? 'h3' : 'h1'} component="p">{p.name}</Typography>
      <Typography variant="body2">{centreAddress(p)}</Typography>
      {phones && <Typography variant="body2">Phone: {phones}</Typography>}
      {!small && p.timings && <Typography variant="body2">{p.timings}</Typography>}
      {!small && p.registrationNo && <Typography variant="body2">Clinic registration no. {p.registrationNo}</Typography>}
    </Box>
  );
}

function Token({ v }: { v: api.VisitView }) {
  return (
    <>
      <PrintBar visitId={v.id} />
      <Paper sx={{ p: 2, maxWidth: 320, textAlign: 'center', '@media print': { ...INK, maxWidth: '72mm' } }}>
        <Heading centreId={v.centreId} small />
        <Divider sx={{ my: 1 }} />
        <Typography variant="body2">Token</Typography>
        <Typography component="h1" sx={{ fontSize: 56, fontWeight: 700, lineHeight: 1.1 }}>{v.tokenNo}</Typography>
        <Typography variant="body1" sx={{ fontWeight: 600 }}>{v.patientName}</Typography>
        <Typography variant="body2">{v.patientUhid}</Typography>
        <Typography variant="body2">{dateLabel(v.visitDate)}, {clock(v.checkedInAt)}</Typography>
        <Typography variant="body2">Doctor: {v.consultantName ?? 'Any available'}</Typography>
        <Divider sx={{ my: 1 }} />
        <Typography variant="body2">Please wait for the eye test first, then the doctor.</Typography>
      </Paper>
    </>
  );
}

function Sheet({ visit: v, title, children, signature }: { visit: api.VisitView; title: string; children: ReactNode; signature: ReactNode }) {
  const centre = useCentreProfile(v.centreId).data;
  return (
    <>
      <PrintBar visitId={v.id} />
      <Paper sx={{ p: 4, maxWidth: 820, '@media print': { ...INK, maxWidth: 'none' } }}>
        <Heading centreId={v.centreId} />
        <Divider sx={{ my: 2 }} />
        <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 0.5, mb: 2 }}>
          <Typography variant="body1"><strong>{v.patientName}</strong> · {ageSex(v.patientAge, v.patientSex)}</Typography>
          <Typography variant="body1" sx={{ textAlign: 'right' }}>{dateLabel(v.visitDate)}</Typography>
          <Typography variant="body2">Patient no. {v.patientUhid}</Typography>
          <Typography variant="body2" sx={{ textAlign: 'right' }}>Token {v.tokenNo}</Typography>
        </Box>
        <Typography variant="h2" component="h1" sx={{ mb: 1.5 }}>{title}</Typography>
        {children}
        <Box sx={{ mt: 6, textAlign: 'right', breakInside: 'avoid' }}>{signature}</Box>
        {centre?.printNote && (
          <>
            <Divider sx={{ my: 2 }} />
            <Typography variant="body2" sx={{ whiteSpace: 'pre-line' }}>{centre.printNote}</Typography>
          </>
        )}
      </Paper>
    </>
  );
}

function Doctor({ c }: { c: Pick<api.PatientCopy, 'doctorName' | 'doctorTitle' | 'doctorQualification' | 'doctorRegistrationNo'> }) {
  return (
    <>
      <Typography variant="body1" sx={{ fontWeight: 600 }}>{[c.doctorTitle, c.doctorName].filter(Boolean).join(' ')}</Typography>
      {c.doctorQualification && <Typography variant="body2">{c.doctorQualification}</Typography>}
      {c.doctorRegistrationNo
        ? <Typography variant="body2">Reg. no. {c.doctorRegistrationNo}</Typography>
        : <Typography variant="body2" color="warning.main" sx={{ displayPrint: 'none' }}>The doctor’s registration number is missing. Add it to the staff record.</Typography>}
    </>
  );
}

function Medicines({ text }: { text?: string | null }) {
  const list = parseMedicines(text);
  if (list.length === 0) {
    return <Typography variant="body1" sx={{ mb: 2 }}>No medicines prescribed.</Typography>;
  }
  return (
    <Table size="small" aria-label="Medicines" sx={{ mb: 2 }}>
      <TableHead>
        <TableRow><TableCell>No.</TableCell><TableCell>Medicine</TableCell><TableCell>Dose</TableCell><TableCell>Where</TableCell><TableCell>How often</TableCell><TableCell>How long</TableCell></TableRow>
      </TableHead>
      <TableBody>
        {list.map((m, i) => (
          <TableRow key={i} sx={{ breakInside: 'avoid' }}>
            <TableCell>{i + 1}</TableCell>
            <TableCell colSpan={m.dose || m.eye || m.frequency || m.duration ? 1 : 5}><strong>{m.name}</strong></TableCell>
            {(m.dose || m.eye || m.frequency || m.duration) && (
              <><TableCell>{m.dose}</TableCell><TableCell>{m.eye}</TableCell><TableCell>{m.frequency}</TableCell><TableCell>{m.duration}</TableCell></>
            )}
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}

function Line({ label, children }: { label: string; children: ReactNode }) {
  return children ? <Typography variant="body1" sx={{ mb: 1, whiteSpace: 'pre-line' }}><strong>{label}: </strong>{children}</Typography> : null;
}

function Prescription({ c }: { c: api.PatientCopy }) {
  return (
    <>
      <Line label="Diagnosis">{c.diagnosis}</Line>
      <Medicines text={c.medications} />
      <Line label="Advice">{c.advice}</Line>
      {c.glassesPrescribed && <Line label="Glasses">See the separate glasses prescription.</Line>}
      {c.visit?.surgeryAdvised && <Line label="Surgery">Advised. Please speak to the counsellor.</Line>}
      <Line label="Next visit">{c.visit?.followUpOn && dateLabel(c.visit.followUpOn)}</Line>
    </>
  );
}

function Glasses({ r }: { r?: api.OptometryView }) {
  const has = r && [r.sphRe, r.cylRe, r.sphLe, r.cylLe, r.addRe, r.addLe].some((x) => x !== undefined && x !== null);
  if (!has) {
    return <Alert severity="info">No glasses were prescribed at this visit, or the lens power was not recorded.</Alert>;
  }
  const rows: Array<[string, number | undefined, number | undefined, number | undefined, number | undefined, string | undefined]> = [
    ['Right eye', r.sphRe, r.cylRe, r.axisRe, r.addRe, r.bcvaRe],
    ['Left eye', r.sphLe, r.cylLe, r.axisLe, r.addLe, r.bcvaLe],
  ];
  return (
    <Table size="small" aria-label="Lens power">
      <TableHead>
        <TableRow><TableCell /><TableCell>Sphere</TableCell><TableCell>Cylinder</TableCell><TableCell>Axis</TableCell><TableCell>Near add</TableCell><TableCell>Vision with glasses</TableCell></TableRow>
      </TableHead>
      <TableBody>
        {rows.map(([eye, sph, cyl, axis, add, va]) => (
          <TableRow key={eye}>
            <TableCell component="th" scope="row">{eye}</TableCell>
            <TableCell>{dioptre(sph)}</TableCell>
            <TableCell>{cyl ? dioptre(cyl) : '—'}</TableCell>
            <TableCell>{cyl && axis !== undefined && axis !== null ? `${axis}°` : '—'}</TableCell>
            <TableCell>{add ? dioptre(add) : '—'}</TableCell>
            <TableCell>{va ?? '—'}</TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}

function Summary({ c }: { c: api.VisitChart }) {
  const o = c.optometry;
  const n = c.consultation!;
  const both = (re?: string | number | null, le?: string | number | null) => (re || le ? `right eye ${re ?? '—'}, left eye ${le ?? '—'}` : undefined);
  return (
    <>
      <Line label="Complaint">{c.visit?.chiefComplaint}</Line>
      <Line label="History">{n.history}</Line>
      <Line label="Vision without glasses">{both(o?.ucvaRe, o?.ucvaLe)}</Line>
      <Line label="Best corrected vision">{both(o?.bcvaRe, o?.bcvaLe)}</Line>
      <Line label="Eye pressure (mmHg)">{both(o?.iopRe, o?.iopLe)}</Line>
      <Line label="Front of the eye">{both(n.anteriorSegmentRe, n.anteriorSegmentLe)}</Line>
      <Line label="Back of the eye">{both(n.posteriorSegmentRe, n.posteriorSegmentLe)}</Line>
      <Line label="Diagnosis">{n.diagnosis && [n.diagnosis, n.diagnosisCode].filter(Boolean).join(' · ')}</Line>
      <Line label="Surgery advised">{n.surgeryAdvised && `${n.surgeryProcedure}, ${eyeLabel(n.surgeryEye).toLowerCase()}`}</Line>
      <Medicines text={n.medications} />
      <Line label="Advice">{n.advice}</Line>
      <Line label="Next visit">{c.visit?.followUpOn && dateLabel(c.visit.followUpOn)}</Line>
    </>
  );
}
