import { Box, Button, Divider, Paper, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { Link as RouterLink } from 'react-router';

import { PageHeader } from '../../components/PageHeader';
import { useWorkingCentre } from './common';
import { Heading, INK } from './paper';

const line = { borderBottom: 1, borderColor: 'text.secondary', height: 26 };

function Blank({ label, rows = 1 }: { label: string; rows?: number }) {
  return (
    <Box sx={{ mb: 1 }}>
      <Typography variant="body2">{label}</Typography>
      {Array.from({ length: rows }, (_, i) => <Box key={i} sx={line} />)}
    </Box>
  );
}

const grid = { display: 'grid', gridTemplateColumns: '1fr 1fr', columnGap: 3 };

/** One blank visit sheet, in the order of the screens, for the time without internet or electricity. Print some and keep them at every desk. */
export function PaperForms() {
  const { centreId } = useWorkingCentre();
  return (
    <>
      <Box sx={{ displayPrint: 'none' }}>
        <PageHeader title="Paper forms" subtitle="Keep 50 printed copies at each branch for the time without internet."
          actions={<><Button component={RouterLink} to="/help/manual/when-the-system-is-down">What to do</Button><Button variant="contained" onClick={() => window.print()}>Print</Button></>} />
      </Box>
      <Paper sx={{ p: 4, maxWidth: 820, '@media print': { ...INK, maxWidth: 'none' } }}>
        <Heading centreId={centreId} small />
        <Divider sx={{ my: 1 }} />
        <Typography variant="h2" component="h1" sx={{ mb: 1 }}>Visit sheet (no internet)</Typography>
        <Box sx={grid}>
          <Blank label="Paper token (P1, P2, …)" /><Blank label="Date and time" />
          <Blank label="Name" /><Blank label="Patient no., if known" />
          <Blank label="Mobile" /><Blank label="Age and sex" />
          <Blank label="Address" /><Blank label="New, review or after surgery; doctor" />
        </Box>
        <Blank label="Complaint. ALLERGIES" rows={2} />
        <Table size="small" aria-label="Eye test">
          <TableHead><TableRow><TableCell>Eye test</TableCell><TableCell>Vision</TableCell><TableCell>With glasses</TableCell><TableCell>Near</TableCell><TableCell>Sph</TableCell><TableCell>Cyl</TableCell><TableCell>Axis</TableCell><TableCell>Add</TableCell><TableCell>Best</TableCell><TableCell>Pressure</TableCell></TableRow></TableHead>
          <TableBody>
            {['Right eye', 'Left eye'].map((e) => <TableRow key={e} sx={{ height: 36 }}><TableCell component="th" scope="row">{e}</TableCell>{Array.from({ length: 9 }, (_, i) => <TableCell key={i} sx={{ borderLeft: 1, borderColor: 'divider' }} />)}</TableRow>)}
          </TableBody>
        </Table>
        <Box sx={{ ...grid, mt: 1 }}>
          <Blank label="Examination, right eye" rows={2} /><Blank label="Examination, left eye" rows={2} />
        </Box>
        <Blank label="Diagnosis and eye" />
        <Blank label="Medicines: name, dose, which eye, how often, how long" rows={4} />
        <Box sx={grid}>
          <Blank label="Advice" /><Blank label="Next visit" />
          <Blank label="Surgery advised: procedure and eye" /><Blank label="Doctor’s name and signature" />
          <Blank label="Charges and total" /><Blank label="Paid: amount, cash or UPI number, receipt book no." />
        </Box>
        <Typography variant="body2" sx={{ mt: 1 }}>Typed into the system by: ____________________ Date: ____________</Typography>
      </Paper>
    </>
  );
}
