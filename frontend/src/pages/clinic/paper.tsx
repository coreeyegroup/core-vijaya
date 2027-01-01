import { Box, Button, Stack, Typography } from '@mui/material';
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
  const phones = [p.phone, p.mobile].filter(Boolean).join(', ');
  return (
    <Box sx={{ textAlign: 'center' }}>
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

