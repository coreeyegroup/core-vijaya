import { Button, Dialog, DialogActions, DialogContent, DialogTitle, Typography } from '@mui/material';
import { useEffect, useRef, useState } from 'react';

import * as api from '../api/generated/core-vijaya';
import { signOut } from '../auth/signin';

const KEY = 'core-vijaya.last-active';
const WARN_SECONDS = 60;
const PING_MS = 5 * 60_000;

function write(at: number) {
  try {
    window.localStorage.setItem(KEY, String(at));
  } catch {
    /* storage unavailable: this tab counts alone */
  }
}

/** Another tab of the same browser counts as use. */
function lastActive(own: number): number {
  try {
    return Math.max(own, Number(window.localStorage.getItem(KEY)) || 0);
  } catch {
    return own;
  }
}

/**
 * Signs out a computer nobody uses. Screens refresh by themselves, so the server alone cannot tell that the person left.
 * While somebody is typing a long note, it keeps the server session open.
 */
export function IdleGuard({ minutes }: { minutes: number }) {
  const [left, setLeft] = useState<number | undefined>();
  const own = useRef(0);
  useEffect(() => {
    let pinged = Date.now();
    own.current = Date.now();
    write(own.current);
    let wrote = own.current;
    const used = () => {
      own.current = Date.now();
      if (own.current - wrote > 5_000) {
        wrote = own.current;
        write(own.current);
      }
    };
    const events = ['pointerdown', 'keydown', 'wheel', 'touchstart'] as const;
    events.forEach((e) => window.addEventListener(e, used, { passive: true }));
    const timer = window.setInterval(() => {
      const last = lastActive(own.current);
      const seconds = Math.ceil((last + minutes * 60_000 - Date.now()) / 1000);
      if (seconds <= 0) {
        window.clearInterval(timer);
        signOut();
        return;
      }
      setLeft(seconds <= WARN_SECONDS ? seconds : undefined);
      if (Date.now() - pinged > PING_MS && last > pinged) {
        pinged = Date.now();
        api.me().catch(() => undefined);
      }
    }, 1_000);
    return () => {
      window.clearInterval(timer);
      events.forEach((e) => window.removeEventListener(e, used));
    };
  }, [minutes]);
  const stay = () => {
    own.current = Date.now();
    write(own.current);
    setLeft(undefined);
  };
  return (
    <Dialog open={left !== undefined} onClose={stay} aria-labelledby="idle-title">
      <DialogTitle id="idle-title">Are you still there?</DialogTitle>
      <DialogContent><Typography variant="body1">Nobody has used this computer for a while. You will be signed out in {left} seconds. Text that is not saved will be lost.</Typography></DialogContent>
      <DialogActions>
        <Button onClick={signOut}>Sign out now</Button>
        <Button variant="contained" onClick={stay} autoFocus>Stay signed in</Button>
      </DialogActions>
    </Dialog>
  );
}
