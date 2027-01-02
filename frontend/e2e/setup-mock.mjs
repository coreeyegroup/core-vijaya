// Import, training, opening checks. Keeps ticks and problems in memory, per browser persona.
import { readFileSync } from 'node:fs';
const lists = JSON.parse(readFileSync(new URL('../../backend/src/main/resources/setup/checklists.json', import.meta.url), 'utf8'));
const marks = new Map();
let batches = [];
const problems = new Map();
const column = (key, label, required, example, ...aliases) => ({ key, label, required, example, aliases });
const templates = [
  { kind: 'PRICES', name: 'Price list', columns: [column('name', 'Name', true, 'Consultation', 'service'), column('price', 'Price', true, '600', 'rate'), column('gst', 'GST %', false, '0')] },
  { kind: 'STAFF', name: 'Staff', columns: [column('givenName', 'First name', true, 'Asha'), column('job', 'Job', true, 'Reception'), column('branch', 'Branch', true, 'VJN')] },
  { kind: 'PATIENTS', name: 'Old patients', columns: [column('oldNumber', 'Old file number', false, '4521', 'mrn'), column('name', 'Full name', true, 'Lakshmi Devi', 'patient name'), column('mobile', 'Mobile', false, '9000000001', 'phone')] },
];
const results = (rows) => rows.map((r) => ({ line: r.line, label: r.values.name ?? r.values.givenName ?? '', ...(r.values.name || r.values.givenName ? { status: 'NEW' } : { status: 'ERROR', message: 'Full name is missing' }) }));
export function setupRoute(method, path, query, body, who, agent) {
  let m;
  if (path === '/v1/imports/templates') return templates;
  if (method === 'GET' && path === '/v1/imports') return batches;
  if (path === '/v1/imports/check') return results(body.rows);
  if (method === 'POST' && path === '/v1/imports') {
    const rows = results(body.rows);
    const batchId = body.batchId ?? `b${batches.length + 1}`;
    if (!body.batchId) batches = [{ id: batchId, kind: body.kind, fileName: body.fileName, centreNames: 'Vijayanagar', created: rows.filter((r) => r.status === 'NEW').length, changed: 0, byName: 'Test', createdAt: '2027-01-02T10:00:00Z' }, ...batches];
    return { batchId, rows, logins: body.kind === 'STAFF' ? [{ name: 'Asha Rao', username: 'e10099', temporaryPassword: 'Once-1234' }] : [] };
  }
  if ((m = path.match(/^\/v1\/imports\/([^/]+)\/undo$/))) {
    batches = batches.map((b) => (b.id === m[1] ? { ...b, undoneAt: '2027-01-02T11:00:00Z' } : b));
    return { undone: 2, kept: [] };
  }
  if (path === '/v1/checklists') return lists;
  if (path === '/v1/training/mine') return who === 'priya.reception' ? [{ personId: 'p1', personName: 'Priya Sharma', checklistCode: 'JOB_RECEPTION', jobTitle: 'Reception', done: 0, total: 7, trained: false }] : [];
  if (/^\/v1\/centres\/[^/]+\/training$/.test(path)) return [{ personId: 'p1', personName: 'Priya Sharma', username: 'e10001', checklistCode: 'JOB_RECEPTION', jobTitle: 'Reception', done: 7, total: 7, trained: marks.has(agent + 'JOB_RECEPTION/p1///TRAINED'), trainedByName: 'Admin' }];
  if ((m = path.match(/^\/v1\/checklists\/([^/]+)\/marks$/))) {
    const k = (s) => `${agent}${m[1]}/${s.personId ?? ''}/${s.centreId ?? ''}/${s.day ?? ''}/`;
    const key = k(method === 'GET' ? Object.fromEntries(query) : body);
    if (method === 'PUT') {
      if (body.status === 'OPEN') marks.delete(key + body.itemCode);
      else marks.set(key + body.itemCode, { itemCode: body.itemCode, status: body.status, note: body.note, byName: 'Test', markedAt: '2027-01-02T10:00:00Z' });
    }
    return [...marks].filter(([x]) => x.startsWith(key)).map(([, v]) => v);
  }
  if (/\/readiness$/.test(path)) return [{ code: 'PRICES', title: 'Price list', state: 'MISSING', detail: 'No price yet, so nobody can be billed', link: '/import' }, { code: 'STAFF', title: 'A login for every job', state: 'OK', detail: 'Every job has a person', link: '/staff-access' }];
  if (/\/centres\/[^/]+\/problems$/.test(path)) {
    const mine = problems.get(agent) ?? [];
    if (method === 'GET') return mine;
    const p = { ...body, id: `p${mine.length + 1}`, status: 'OPEN', reportedByName: 'Priya Sharma', reportedAt: '2027-01-02T10:00:00Z' };
    problems.set(agent, [p, ...mine]);
    return p;
  }
  if ((m = path.match(/^\/v1\/problems\/([^/]+)\/close$/))) {
    problems.set(agent, (problems.get(agent) ?? []).map((p) => (p.id === m[1] ? { ...p, status: 'CLOSED', answer: body.answer } : p)));
    return problems.get(agent)[0];
  }
  if (path === '/v1/branches-together') return { patientsSeenAtBoth: 3, possibleDuplicates: 1, staff: [{ name: 'Meera Nair', username: 'e10007', jobs: ['Doctor, Vijayanagar', 'Doctor, Nagadevanahalli'] }], clashes: [{ doctorName: 'Meera Nair', date: '2027-02-01', firstTime: '10:00:00', firstCentre: 'Vijayanagar', secondTime: '10:30:00', secondCentre: 'Nagadevanahalli' }] };
  return undefined;
}
