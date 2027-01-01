/**
 * Practice with test patients (ADR-0023). Kept per browser tab, so another tab with real patients is never switched
 * along. The server separates the two; this only says which one the tab works with.
 */
const KEY = 'core-vijaya.test-patients';

export function testPatientsOn(): boolean {
  try {
    return window.sessionStorage.getItem(KEY) === 'on';
  } catch {
    return false;
  }
}

export function forgetTestPatients(): void {
  try {
    window.sessionStorage.removeItem(KEY);
  } catch {
    /* storage unavailable: it was never switched on */
  }
}

/** Loads the application again, so nothing of the other kind stays on the screen. */
export function switchTestPatients(on: boolean): void {
  if (on) {
    window.sessionStorage.setItem(KEY, 'on');
  } else {
    forgetTestPatients();
  }
  window.location.assign(`${__BASE_PATH__}/staff/`);
}
