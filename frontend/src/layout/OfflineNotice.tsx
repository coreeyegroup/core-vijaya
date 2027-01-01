import { Alert } from '@mui/material';
import { useSyncExternalStore } from 'react';

function subscribe(change: () => void) {
  window.addEventListener('online', change);
  window.addEventListener('offline', change);
  return () => {
    window.removeEventListener('online', change);
    window.removeEventListener('offline', change);
  };
}

export function OfflineNotice() {
  const online = useSyncExternalStore(subscribe, () => navigator.onLine);
  return online ? null : (
    <Alert severity="error" sx={{ mb: 2, displayPrint: 'none' }}>No internet. Nothing is saved now. Keep this page open so your text stays, and write on the paper forms until it is back.</Alert>
  );
}
