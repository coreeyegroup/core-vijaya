import { Alert, Button, Chip, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link as RouterLink } from 'react-router';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { PageHeader } from '../../components/PageHeader';
import { ProblemAlert } from '../../components/ProblemAlert';
import { addDays, clock, dateLabel, hhmm, NeedPermission, todayIst, useWorkingCentre } from './common';

/** Digits with the country code, as WhatsApp wants them. Ten digits are an Indian number. */
export function phoneDigits(mobile?: string): string | undefined {
  const d = (mobile ?? '').replace(/\D/g, '').replace(/^0+/, '');
  return d.length === 10 ? `91${d}` : d.length > 10 ? d : undefined;
}

const KIND: Record<string, string> = { APPOINTMENT: 'Appointment', FOLLOW_UP: 'Next visit due' };
const CHANNEL: Record<string, string> = { WHATSAPP: 'WhatsApp', SMS: 'SMS', CALL: 'Phone call' };

/** Who to remind. The clinic's own phone or WhatsApp sends each message; the system prepares the text and remembers it. */
export function Reminders() {
  const session = useSession();
  const { centreId, centreName } = useWorkingCentre();
  const ok = session.hasAtCentre('messages.send', centreId);
  const [day, setDay] = useState(addDays(todayIst(), 1));
  const [editing, setEditing] = useState(false);
  const practising = !!session.me.testPatients;
  const q = useQuery({ queryKey: ['reminders', centreId, day], queryFn: () => api.reminders(centreId!, { day }), enabled: ok && !!centreId && !!day });
  const sent = useAction((v: { r: api.Reminder; channel: string }) => api.reminderSent(centreId!, { kind: v.r.kind!, sourceRef: v.r.sourceRef!, channel: v.channel }), { invalidate: [['reminders']], success: 'Noted as sent' });
  const send = (r: api.Reminder, channel: string) => {
    const phone = phoneDigits(r.mobile);
    const text = encodeURIComponent(r.text ?? '');
    // Numbers of test patients can belong to a stranger: nothing is opened while practising.
    if (!practising && channel !== 'CALL') {
      window.open(channel === 'WHATSAPP' ? `https://wa.me/${phone}?text=${text}` : `sms:+${phone}?body=${text}`, '_blank', 'noopener');
    }
    sent.mutate({ r, channel });
  };
  return (
    <>
      <PageHeader title="Reminders" subtitle={<>{centreName} · appointments of the day, and next visits due</>}
        actions={session.hasAtCentre('org.centre.configure', centreId) && <Button onClick={() => setEditing(true)}>Change the text</Button>} />
      <NeedPermission ok={ok} what="reminders">
        {practising && <Alert severity="info" sx={{ mb: 2 }}>You practise with test patients: nothing is sent.</Alert>}
        <TextField label="Appointments on" type="date" value={day} onChange={(e) => setDay(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} sx={{ mb: 2 }} />
        <ProblemAlert error={q.error ?? sent.error} />
        <DataTable rows={q.data} rowKey={(r) => r.sourceRef ?? ''} loading={q.isLoading} empty="Nobody to remind."
          columns={[
            { key: 'p', header: 'Patient', render: (r) => <><RouterLink to={`/patients/${r.patientId}`}>{r.patientName}</RouterLink> <Typography component="span" variant="caption" color="text.secondary">{r.mobile ?? 'no mobile'}</Typography></>, value: (r) => `${r.patientName} ${r.mobile ?? ''}` },
            { key: 'k', header: 'For', render: (r) => KIND[r.kind ?? ''], value: (r) => KIND[r.kind ?? ''] },
            { key: 'd', header: 'When', render: (r) => <>{dateLabel(r.date)} {r.time ? hhmm(r.time) : ''}</>, value: (r) => r.date },
            { key: 'last', header: 'Reminded', render: (r) => r.lastSentAt ? <Chip size="small" color="success" label={`${CHANNEL[r.lastChannel ?? '']} · ${clock(r.lastSentAt)}`} /> : '–' },
            { key: 'act', header: '', align: 'right', render: (r) => (
              <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end', alignItems: 'center' }}>
                {r.consent === 'YES' && phoneDigits(r.mobile) && <Button size="small" variant="contained" onClick={() => send(r, 'WHATSAPP')}>WhatsApp</Button>}
                {r.consent === 'YES' && phoneDigits(r.mobile) && <Button size="small" onClick={() => send(r, 'SMS')}>SMS</Button>}
                {r.consent === 'NOT_ASKED' && <Typography variant="caption">Ask first: may we send messages?</Typography>}
                {r.consent === 'NO' && <Typography variant="caption">Does not want messages</Typography>}
                <Button size="small" onClick={() => send(r, 'CALL')}>Called</Button>
              </Stack>
            ) },
          ]} />
        <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>WhatsApp or the SMS program opens with the text ready. You press Send there. The system cannot see if it arrived.</Typography>
      </NeedPermission>
      {editing && centreId && <TextDialog centreId={centreId} onClose={() => setEditing(false)} />}
    </>
  );
}

function TextDialog({ centreId, onClose }: { centreId: string; onClose: () => void }) {
  const q = useQuery({ queryKey: ['message-templates', centreId], queryFn: () => api.messageTemplates(centreId) });
  const [text, setText] = useState<Record<string, string>>({});
  const save = useAction(async () => {
    for (const [kind, body] of Object.entries(text)) {
      await api.saveMessageTemplate(centreId, { kind, body });
    }
  }, { invalidate: [['message-templates'], ['reminders']], success: 'Text saved', onDone: onClose });
  return (
    <FormDialog open title="Text of the reminders" submitLabel="Save" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error ?? q.error}
      intro={<Typography variant="body2" color="text.secondary">These words are filled in: {'{name} {date} {time} {branch} {phone}'}. Do not write an illness or a medicine.</Typography>}>
      {(q.data ?? []).map((t) => (
        <TextField key={t.kind} label={KIND[t.kind ?? '']} multiline minRows={3} value={text[t.kind!] ?? t.body ?? ''} onChange={(e) => setText({ ...text, [t.kind!]: e.target.value })} required />
      ))}
    </FormDialog>
  );
}
