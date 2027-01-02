import { Box, Button, Chip, IconButton, MenuItem, Stack, TextField, Typography } from '@mui/material';
import DeleteOutlined from '@mui/icons-material/DeleteOutlined';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import * as api from '../../api/generated/core-vijaya';
import { useAction } from '../../api/useAction';
import { useSession } from '../../auth/session';
import { useNotify } from '../../components/Notifier';
import { DataTable } from '../../components/DataTable';
import { FormDialog } from '../../components/FormDialog';
import { ProblemAlert } from '../../components/ProblemAlert';
import { StatusChip } from '../../components/StatusChip';
import { dateLabel, money } from '../clinic/common';
import { ReasonDialog } from '../clinic/dialogs';
import { ItemPicker } from './common';

const STATUS: Record<string, string> = {
  PENDING: 'Waiting for approval', APPROVED: 'Approved, order it', REJECTED: 'Refused', PARTLY_RECEIVED: 'Partly received', RECEIVED: 'Received', CANCELLED: 'Cancelled',
};

/** The order as plain text, to paste into a message or e-mail to the supplier. */
export function orderText(o: api.PurchaseOrderView, centreName?: string): string {
  return [`${centreName ?? ''} · Order ${o.orderNo}`, ...(o.lines ?? []).map((l, i) => `${i + 1}. ${l.itemName}: ${l.quantity} ${l.unit}`), ...(o.note ? [o.note] : [])].join('\n');
}

export function PurchaseOrders({ centreId, centreName, storeId, onReceive }: { centreId: string; centreName?: string; storeId: string; onReceive: (o: api.PurchaseOrderView) => void }) {
  const session = useSession();
  const notify = useNotify();
  const at = (p: string) => session.hasAtCentre(p, centreId);
  const [creating, setCreating] = useState(false);
  const [refusing, setRefusing] = useState<api.PurchaseOrderView | undefined>();
  const q = useQuery({ queryKey: ['purchase-orders', centreId], queryFn: () => api.purchaseOrders(centreId) });
  const decide = useAction((v: { o: api.PurchaseOrderView; approve: boolean; note?: string }) => api.decidePurchaseOrder(v.o.id!, { approve: v.approve, note: v.note, expectedVersion: v.o.version ?? 0 }),
    { invalidate: [['purchase-orders']], success: 'Order decided' });
  const cancel = useAction((o: api.PurchaseOrderView) => api.cancelPurchaseOrder(o.id!, { expectedVersion: o.version ?? 0 }), { invalidate: [['purchase-orders']], success: 'Order cancelled' });
  return (
    <>
      {at('inventory.purchase.request') && <Button variant="contained" sx={{ mb: 1 }} disabled={!storeId} onClick={() => setCreating(true)}>New order</Button>}
      <ProblemAlert error={q.error ?? decide.error ?? cancel.error} />
      <DataTable rows={q.data} rowKey={(r) => r.id ?? ''} loading={q.isLoading} empty="No purchase orders yet."
        columns={[
          { key: 'no', header: 'Order', render: (r) => <>{r.orderNo} <Typography component="span" variant="caption" color="text.secondary">{dateLabel(r.requestedAt?.slice(0, 10))} · {r.requestedByName}</Typography></>, value: (r) => r.orderNo },
          { key: 'sup', header: 'Supplier', render: (r) => <>{r.supplierName} <Typography component="span" variant="caption" color="text.secondary">for {r.storeName}</Typography></>, value: (r) => r.supplierName },
          { key: 'lines', header: 'Items (received / ordered)', render: (r) => (r.lines ?? []).map((l) => <div key={l.itemId}>{l.itemName}: {l.receivedQty} / {l.quantity}</div>), value: (r) => (r.lines ?? []).map((l) => l.itemName).join(' ') },
          { key: 'cost', header: 'Cost', align: 'right', render: (r) => money(r.totalCost), value: (r) => r.totalCost },
          { key: 's', header: 'Status', render: (r) => <><Chip size="small" label={STATUS[r.status ?? '']} color={r.status === 'PENDING' ? 'warning' : r.status === 'RECEIVED' ? 'success' : 'default'} />{r.decisionNote && <Typography variant="caption" component="div">{r.decisionNote}</Typography>}</>, value: (r) => STATUS[r.status ?? ''] },
          { key: 'act', header: '', align: 'right', render: (r) => (
            <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end' }}>
              {r.status === 'PENDING' && at('inventory.purchase.approve') && <Button size="small" variant="contained" onClick={() => decide.mutate({ o: r, approve: true })}>Approve</Button>}
              {r.status === 'PENDING' && at('inventory.purchase.approve') && <Button size="small" onClick={() => setRefusing(r)}>Refuse…</Button>}
              {['APPROVED', 'PARTLY_RECEIVED'].includes(r.status ?? '') && at('inventory.receive') && <Button size="small" variant="contained" onClick={() => onReceive(r)}>Receive</Button>}
              {['APPROVED', 'PARTLY_RECEIVED'].includes(r.status ?? '') && <Button size="small" onClick={() => { void navigator.clipboard.writeText(orderText(r, centreName)).then(() => notify('Copied. Paste it into a message to the supplier')); }}>Copy text</Button>}
              {['PENDING', 'APPROVED'].includes(r.status ?? '') && at('inventory.purchase.request') && <Button size="small" onClick={() => cancel.mutate(r)}>Cancel</Button>}
            </Stack>
          ) },
        ]} />
      {creating && <OrderDialog storeId={storeId} onClose={() => setCreating(false)} />}
      {refusing && <ReasonDialog title={`Refuse ${refusing.orderNo}`} submitLabel="Refuse" success="Order refused" onClose={() => setRefusing(undefined)} run={(note) => decide.mutateAsync({ o: refusing, approve: false, note })} />}
    </>
  );
}

type Line = { key: number; item?: api.ItemView; quantity: string; unitCost: string };

function OrderDialog({ storeId, onClose }: { storeId: string; onClose: () => void }) {
  const suppliers = useQuery({ queryKey: ['suppliers'], queryFn: () => api.suppliers() });
  const stock = useQuery({ queryKey: ['stock', storeId], queryFn: () => api.stock(storeId) });
  const items = useQuery({ queryKey: ['items', 'order'], queryFn: () => api.items({}) });
  const [supplierId, setSupplierId] = useState('');
  const [note, setNote] = useState('');
  const [lines, setLines] = useState<Line[]>([{ key: 1, quantity: '', unitCost: '' }]);
  const set = (k: number, patch: Partial<Line>) => setLines((ls) => ls.map((l) => (l.key === k ? { ...l, ...patch } : l)));
  const low = (stock.data ?? []).filter((s) => s.belowReorder);
  const active = (suppliers.data ?? []).filter((s) => s.status === 'ACTIVE');
  const save = useAction(() => api.createPurchaseOrder({
    storeId, supplierId, note: note || undefined, lines: lines.filter((l) => l.item).map((l) => ({ itemId: l.item!.id!, quantity: Number(l.quantity), unitCost: Number(l.unitCost) })),
  }), { invalidate: [['purchase-orders']], success: (o) => `Order ${o.orderNo} waits for approval`, onDone: onClose });
  return (
    <FormDialog open title="New purchase order" submitLabel="Send for approval" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error ?? suppliers.error} maxWidth="md"
      intro={<Typography variant="body2" color="text.secondary">Another person must approve the order.{active.length === 0 ? ' Add the supplier first, in the tab Suppliers.' : ''}</Typography>}>
      <TextField select label="Supplier" value={supplierId} onChange={(e) => setSupplierId(e.target.value)} required>
        {active.map((s) => <MenuItem key={s.id} value={s.id}>{s.name}</MenuItem>)}
      </TextField>
      {lines.map((l) => (
        <Stack key={l.key} direction={{ xs: 'column', sm: 'row' }} spacing={1} sx={{ alignItems: { sm: 'center' } }}>
          <Box sx={{ flex: 1, minWidth: 240 }}><ItemPicker value={l.item} onChange={(item) => set(l.key, { item })} /></Box>
          <TextField label="Quantity" value={l.quantity} onChange={(e) => set(l.key, { quantity: e.target.value })} required slotProps={{ htmlInput: { inputMode: 'numeric' } }} sx={{ width: 110 }} />
          <TextField label="Unit cost" value={l.unitCost} onChange={(e) => set(l.key, { unitCost: e.target.value })} required slotProps={{ htmlInput: { inputMode: 'decimal' } }} sx={{ width: 110 }} />
          <IconButton aria-label="Remove line" onClick={() => setLines((ls) => ls.filter((x) => x.key !== l.key))} disabled={lines.length === 1}><DeleteOutlined /></IconButton>
        </Stack>
      ))}
      <Stack direction="row" spacing={1}>
        <Button onClick={() => setLines((ls) => [...ls, { key: Date.now(), quantity: '', unitCost: '' }])}>Add line</Button>
        {low.length > 0 && <Button onClick={() => setLines(low.map((s, i) => ({ key: i + 1, item: (items.data ?? []).find((x) => x.id === s.itemId), quantity: '', unitCost: '' })))}>Fill in the {low.length} low items</Button>}
      </Stack>
      <TextField label="Note to the supplier" value={note} onChange={(e) => setNote(e.target.value)} />
    </FormDialog>
  );
}

export function Suppliers({ manage }: { manage: boolean }) {
  const q = useQuery({ queryKey: ['suppliers'], queryFn: () => api.suppliers() });
  const [edit, setEdit] = useState<api.SupplierView | 'new' | undefined>();
  return (
    <>
      {manage && <Button variant="contained" sx={{ mb: 1 }} onClick={() => setEdit('new')}>Add supplier</Button>}
      <ProblemAlert error={q.error} />
      <DataTable rows={q.data} rowKey={(r) => r.id ?? ''} loading={q.isLoading} empty="No suppliers yet." onRowClick={manage ? (r) => setEdit(r) : undefined}
        columns={[
          { key: 'n', header: 'Name', render: (r) => r.name, value: (r) => r.name },
          { key: 'p', header: 'Phone', render: (r) => r.phone ?? '', value: (r) => r.phone },
          { key: 'g', header: 'GSTIN', render: (r) => r.gstin ?? '', value: (r) => r.gstin },
          { key: 'd', header: 'Drug licence', render: (r) => r.drugLicence ?? '', value: (r) => r.drugLicence },
          { key: 's', header: 'Status', render: (r) => <StatusChip status={r.status} /> },
        ]} />
      {edit && <SupplierDialog supplier={edit === 'new' ? undefined : edit} onClose={() => setEdit(undefined)} />}
    </>
  );
}

function SupplierDialog({ supplier: s, onClose }: { supplier?: api.SupplierView; onClose: () => void }) {
  const [f, setF] = useState({ name: s?.name ?? '', phone: s?.phone ?? '', email: s?.email ?? '', address: s?.address ?? '', gstin: s?.gstin ?? '', drugLicence: s?.drugLicence ?? '', status: s?.status ?? 'ACTIVE' });
  const set = (k: keyof typeof f) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });
  const body = { ...f, gstin: f.gstin.trim().toUpperCase(), expectedVersion: s?.version };
  const save = useAction(() => (s ? api.updateSupplier(s.id!, body) : api.createSupplier(body)), { invalidate: [['suppliers']], success: 'Supplier saved', onDone: onClose });
  return (
    <FormDialog open title={s ? s.name ?? 'Supplier' : 'Add supplier'} submitLabel="Save" onClose={onClose} onSubmit={() => save.mutate(undefined)} busy={save.isPending} error={save.error}>
      <TextField label="Name" value={f.name} onChange={set('name')} required autoFocus />
      <Stack direction="row" spacing={2}><TextField label="Phone" value={f.phone} onChange={set('phone')} sx={{ flex: 1 }} /><TextField label="E-mail" value={f.email} onChange={set('email')} sx={{ flex: 1 }} /></Stack>
      <TextField label="Address" value={f.address} onChange={set('address')} multiline />
      <Stack direction="row" spacing={2}><TextField label="GSTIN" value={f.gstin} onChange={set('gstin')} sx={{ flex: 1 }} /><TextField label="Drug licence no." value={f.drugLicence} onChange={set('drugLicence')} sx={{ flex: 1 }} /></Stack>
      {s && <TextField select label="Status" value={f.status} onChange={set('status')}><MenuItem value="ACTIVE">In use</MenuItem><MenuItem value="RETIRED">Not used any more</MenuItem></TextField>}
    </FormDialog>
  );
}
