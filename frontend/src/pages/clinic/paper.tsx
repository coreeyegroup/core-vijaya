import { Box, Button, GlobalStyles, Stack, Typography } from '@mui/material';
import { Link as RouterLink } from 'react-router';

import { centreAddress, useCentreProfile } from '../centreProfile';

/** Black on white also for somebody who works in dark mode. */
export const INK = { border: 0, p: 0, '&, & *': { color: 'common.black' } };

export function PrintBar({ back, label }: { back: string; label: string }) {
  return (
    <Stack direction="row" spacing={1} sx={{ displayPrint: 'none', mb: 2 }}>
      <Button variant="contained" onClick={() => window.print()}>Print</Button>
      <Button component={RouterLink} to={back}>{label}</Button>
    </Stack>
  );
}

/** The branch is the one where the visit happened, not the one the user works at. */
export function Heading({ centreId, small, legal }: { centreId?: string; small?: boolean; legal?: boolean }) {
  const p = useCentreProfile(centreId).data;
  if (!p) {
    return null;
  }
  // Only sizes that differ from the usual A4 and 80 mm roll: a fixed size would fight with the printer's own setting.
  const size = small ? { MM58: '58mm 130mm', A5: 'A5' }[p.tokenPaper as 'MM58' | 'A5'] : p.sheetPaper === 'A5' ? 'A5' : undefined;
  const page = size && <GlobalStyles styles={{ '@media print': { '@page': { size, margin: size.startsWith('58') ? '3mm' : '10mm' } } }} />;
  if (!small && p.letterheadMm) {
    return (
      <Box sx={{ textAlign: 'center' }}>
        {page}
        <Box sx={{ height: `${Math.max(p.letterheadMm - 10, 0)}mm`, display: 'grid', placeItems: 'center', border: 1, borderStyle: 'dashed', borderColor: 'divider', '@media print': { border: 0 } }}>
          <Typography variant="body2" color="text.secondary" sx={{ displayPrint: 'none' }}>Your printed letterhead, {p.letterheadMm} mm</Typography>
        </Box>
        {legal && p.legalEntityName && <Typography variant="body2">{p.legalEntityName}{p.gstin ? `, GSTIN: ${p.gstin}` : ''}</Typography>}
      </Box>
    );
  }
  const phones = [p.phone, p.mobile].filter(Boolean).join(', ');
  return (
    <Box sx={{ textAlign: 'center' }}>
      {page}
      <Typography variant={small ? 'h3' : 'h1'} component="p">{p.name}</Typography>
      <Typography variant="body2">{centreAddress(p)}</Typography>
      {phones && <Typography variant="body2">Phone: {phones}</Typography>}
      {legal && p.legalEntityName && <Typography variant="body2">{p.legalEntityName}</Typography>}
      {legal && p.gstin && <Typography variant="body2">GSTIN: {p.gstin}</Typography>}
      {!small && !legal && p.timings && <Typography variant="body2">{p.timings}</Typography>}
      {!small && p.registrationNo && <Typography variant="body2">Clinic registration no. {p.registrationNo}</Typography>}
    </Box>
  );
}

