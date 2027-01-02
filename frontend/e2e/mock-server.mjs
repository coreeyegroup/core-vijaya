// Serves the built staff application at /core-vijaya/ with a mock API (synthetic data,
// same shapes as the backend contract). Used for browser checks and Playwright tests.
//   node e2e/mock-server.mjs [port] [--signed-out]
import { createServer } from 'node:http';
import { readdirSync, readFileSync } from 'node:fs';
import { readFile } from 'node:fs/promises';
import { extname, join } from 'node:path';

import { setupRoute } from './setup-mock.mjs';
import { clinicRoute, extraRoute, diagnosticsRoute, personaMe, supplyRoute } from './clinic-mock.mjs';

const port = Number(process.argv[2] ?? 4173);
let signedIn = !process.argv.includes('--signed-out');
// --persona=<username>: sign in as one of the Vijaya Eye Clinic staff (see clinic-mock.mjs).
const persona = process.argv.find((a) => a.startsWith('--persona='))?.slice('--persona='.length);
const dist = new URL('../dist/', import.meta.url).pathname;
const website = new URL('../website/', import.meta.url).pathname;
// Help chapters from the backend resources, filtered like HelpService (audience line in each file).
const helpRoot = new URL('../../backend/src/main/resources/help/', import.meta.url).pathname;
const helpChapters = ['manual', 'developer'].flatMap((book) => readdirSync(helpRoot + book).filter((f) => /^\d+-.+\.md$/.test(f)).map((f) => {
  const lines = readFileSync(helpRoot + book + '/' + f, 'utf8').split('\n');
  const title = lines.shift().replace(/^#\s+/, '');
  const summary = lines[0].startsWith('>') ? lines.shift().replace(/^>\s*/, '') : '';
  const aud = /^<!--\s*audience:\s*(.*?)\s*-->$/.exec(lines[0].trim());
  if (aud) lines.shift();
  return { book, slug: f.replace(/^\d+-/, '').replace(/\.md$/, ''), order: Number(f.split('-')[0]), title, summary, audience: aud ? aud[1].split(/\s+/) : ['administrator'], body: lines.join('\n').trim() };
}));
function helpFor(who) {
  const held = new Set([...(who.tenantPermissions ?? []), ...(who.centres ?? []).flatMap((c) => c.permissions ?? [])]);
  const admin = (who.tenantPermissions ?? []).includes('iam.role.approve');
  const chapters = helpChapters.filter((c) => c.audience.includes('everyone') || (c.audience.includes('administrator') ? admin : c.audience.some((p) => held.has(p))))
    .map(({ audience, ...c }) => c);
  return { administrator: admin, chapters };
}
// The access guide (GET /v1/access-guide): the catalogue, what the persona holds, and for administrators the whole model.
const guideCatalogue = [
  ...['org.structure.read', 'org.structure.manage', 'org.centre.create', 'org.centre.read', 'org.centre.configure', 'workforce.position.define', 'workforce.read',
    'workforce.establish', 'workforce.person.manage', 'iam.role.read', 'iam.role.draft', 'iam.role.approve', 'iam.user.manage', 'iam.assignment.read',
    'iam.assignment.request', 'iam.assignment.approve', 'iam.assignment.revoke', 'iam.responsibility.manage', 'audit.read', 'patient.read', 'patient.register',
    'opd.queue.read', 'opd.appointment.manage', 'opd.checkin'].map((c) => [c, 'CORE']),
  ...['eye.clinical.read', 'eye.optometry.record', 'eye.consultation.record'].map((c) => [c, 'EYE_CARE']),
  ...['billing.read', 'billing.charge', 'billing.collect', 'billing.discount.approve'].map((c) => [c, 'BILLING']),
  ...['pharmacy.read', 'pharmacy.dispense'].map((c) => [c, 'PHARMACY']),
  ...['lab.read', 'lab.process', 'lab.validate'].map((c) => [c, 'LABORATORY']),
  ...['radiology.read', 'radiology.report'].map((c) => [c, 'RADIOLOGY']),
];
const guideRoles = [
  { code: 'SYSTEM_ADMINISTRATOR', name: 'System administrator', system: true, status: 'ACTIVE', publishedVersion: 1, activeAssignments: 2, positions: [],
    permissions: guideCatalogue.filter(([c]) => /^(org|workforce|iam|audit)\./.test(c)).map(([c]) => c) },
  { code: 'EYE_FRONT_OFFICE', name: 'Eye clinic front office', system: false, status: 'ACTIVE', publishedVersion: 1, activeAssignments: 4, positions: ['Receptionist'],
    permissions: ['org.centre.read', 'patient.read', 'patient.register', 'opd.queue.read', 'opd.appointment.manage', 'opd.checkin', 'billing.read', 'billing.charge', 'billing.collect'] },
  { code: 'EYE_PATHOLOGIST', name: 'Eye clinic pathologist', system: false, status: 'ACTIVE', publishedVersion: 1, activeAssignments: 2, positions: ['Consultant pathologist'],
    permissions: ['org.centre.read', 'patient.read', 'lab.read', 'lab.process', 'lab.validate'] },
];
function accessGuideFor(who) {
  const full = (who.tenantPermissions ?? []).includes('iam.role.approve');
  const where = new Map();
  for (const p of who.tenantPermissions ?? []) where.set(p, [{ scopeType: 'TENANT', scopeName: who.tenantName, role: full ? 'SYSTEM_ADMINISTRATOR' : 'ROLE' }]);
  for (const c of who.centres ?? []) for (const p of c.permissions ?? []) if (!where.has(p)) where.set(p, [{ scopeType: 'CENTRE', scopeName: c.name, role: (who.roles ?? [])[0]?.roleName ?? 'ROLE' }]);
  const permissions = guideCatalogue.map(([code, module]) => ({
    code, area: code.split('.')[0], module, description: `Allows ${code.replace(/\./g, ' ')}`, tenantOnly: ['org.structure.manage', 'iam.role.approve'].includes(code),
    licensed: module !== 'RADIOLOGY', heldAt: where.get(code) ?? [], roles: full ? guideRoles.filter((r) => r.permissions.includes(code)).map((r) => r.code) : [],
  }));
  const modules = [...new Set(guideCatalogue.map(([, m]) => m))].map((code) => ({ code, licensed: code !== 'RADIOLOGY', permissions: guideCatalogue.filter(([, m]) => m === code).length }));
  return {
    full, chainName: who.tenantName, licence: { licenceNo: 'LIC-DEMO-1', plan: 'ENTERPRISE', status: 'ACTIVE', validFrom: '2026-01-01', validTo: null, maxCentres: 50 },
    modules, permissions, roles: full ? guideRoles : [],
    positions: full ? [{ code: 'RECEPTIONIST', title: 'Receptionist', category: 'ADMINISTRATIVE', status: 'ACTIVE', people: 2, roles: ['EYE_FRONT_OFFICE'] },
      { code: 'PATHOLOGIST', title: 'Consultant pathologist', category: 'CLINICAL', status: 'ACTIVE', people: 2, roles: ['EYE_PATHOLOGIST'] }] : [],
  };
}
const T = '0195f000-0000-7000-8000-000000000001';
const id = (n) => `0195f000-0000-7000-8000-${String(n).padStart(12, '0')}`;
const centres = [
  { id: id(101), code: 'BLR-IND', name: 'Indiranagar Eye Hospital', centreType: 'EYE_HOSPITAL', nodeName: 'Bengaluru', legalEntityName: 'Neha Hospitals Pvt Ltd (demo)', status: 'ACTIVE', version: 0, createdAt: '2026-11-04T00:00:00Z' },
  { id: id(102), code: 'BLR-JAY', name: 'Jayanagar Eye Clinic', centreType: 'EYE_CLINIC', nodeName: 'Bengaluru', legalEntityName: 'Neha Eye and Health Care Pvt Ltd (demo)', status: 'ACTIVE', version: 0, createdAt: '2026-11-04T00:00:00Z' },
  { id: id(103), code: 'BLR-OPL', name: 'Peenya Optical Laboratory', centreType: 'OPTICAL_LAB', nodeName: 'Bengaluru', legalEntityName: 'Neha Optical Labs Pvt Ltd (demo)', status: 'ACTIVE', version: 0, createdAt: '2026-11-04T00:00:00Z' },
];
const allPerms = ['org.structure.read', 'org.structure.manage', 'org.centre.create', 'org.centre.read', 'org.centre.configure', 'workforce.position.define', 'workforce.read', 'workforce.establish', 'workforce.person.manage', 'iam.role.read', 'iam.role.draft', 'iam.role.approve', 'iam.user.manage', 'iam.assignment.read', 'iam.assignment.request', 'iam.assignment.approve', 'iam.assignment.revoke', 'iam.responsibility.manage', 'audit.read'];
const me = {
  userId: id(1), username: 'asha.admin', displayName: 'Asha Admin', tenantId: T, tenantName: 'Neha Health Group (demonstration)', demoTenant: true,
  tenantPermissions: allPerms, centres: centres.map((c) => ({ centreId: c.id, code: c.code, name: c.name, permissions: allPerms.filter((p) => !['org.structure.manage', 'workforce.position.define', 'iam.role.read', 'iam.role.draft', 'iam.role.approve'].includes(p)) })),
  pendingApprovals: 1, responsibilities: [], postings: [], roles: [{ roleName: 'System administrator', kind: 'ACCESS', scopeName: 'Neha Health Group (demonstration)' }],
};
const depts = [
  ['RECEPTION', 'Reception and front office', 'ADMINISTRATIVE'], ['OPHTHALMOLOGY', 'Ophthalmology', 'CLINICAL'], ['OPTOMETRY', 'Optometry', 'CLINICAL'],
  ['OPTICAL_RETAIL', 'Optical retail and dispensing', 'OPERATIONS'], ['SURGERY_DAYCARE', 'Surgery and day-care', 'CLINICAL'], ['LABORATORY', 'Laboratory', 'CLINICAL_SUPPORT'],
  ['OPTICAL_MANUFACTURING', 'Optical manufacturing', 'OPERATIONS'],
].map(([code, name, category], i) => ({ id: id(200 + i), code, name, category, status: 'ACTIVE', version: 0 }));
const centreDepts = depts.slice(0, 6).map((d, i) => ({ id: id(300 + i), departmentId: d.id, departmentCode: d.code, departmentName: d.name, category: d.category, validFrom: '2026-11-04', version: 0 }));
const roles = [
  { id: id(401), code: 'SYSTEM_ADMINISTRATOR', name: 'System administrator', system: true, status: 'ACTIVE', publishedVersion: 1, version: 0 },
  { id: id(402), code: 'CENTRE_MANAGER_ACCESS', name: 'Centre manager access', system: false, status: 'ACTIVE', publishedVersion: 1, openVersion: 2, openVersionStatus: 'PENDING_APPROVAL', version: 0 },
  { id: id(403), code: 'FRONT_OFFICE', name: 'Front office', system: false, status: 'ACTIVE', publishedVersion: 1, version: 0 },
];
const pending = [{ id: id(501), kind: 'ACCESS', userId: id(2), username: 'kiran.frontdesk', roleId: id(403), roleName: 'Front office', scopeType: 'CENTRE', scopeId: id(102), scopeName: 'Jayanagar Eye Clinic', status: 'PENDING_APPROVAL', reason: 'New receptionist', requestedByName: 'meena.manager', requestedAt: '2026-11-04T05:00:00Z', version: 0, viaBootstrap: false }];
const user = { id: id(2), personId: id(601), personName: 'Kiran Reddy', username: 'kiran.frontdesk', status: 'ACTIVE', accessVersion: 1, loginLinked: true, version: 0 };
const profile = { personId: id(601), employeeNo: 'E10002', title: 'Dr.', givenName: 'Kiran', familyName: 'Reddy', email: 'kiran@demo.core-vijaya.invalid', mobile: '98450 00001', qualification: 'MBBS, MS', registrationNo: 'KMC 00000', registrationCouncil: 'Karnataka Medical Council', address: '12 Sample Street', privateVisible: true, editable: true, version: 0 };
const centreProfile = (c) => ({ centreId: c.id, code: c.code, name: c.name, main: true, legalEntityName: 'Neha Hospitals Pvt Ltd (demo)', addressLine1: '1 Sample Road', city: 'Bengaluru', state: 'Karnataka', pincode: '560040', phone: '080 0000 0000', timings: 'Mon to Sat, 9:00 am to 9:30 pm', paymentTiming: 'BEFORE_CONSULTATION', deskPrints: true, printNote: 'Emergency: 080 0000 0000', gstin: '29ABCDE1234F1Z5', idleMinutes: 30, version: 0 });
const branchesNow = () => centres.slice(0, 2).map((c) => ({ centreId: c.id, code: c.code, name: c.name }));
const receptionRole = { roleId: id(403), code: 'FRONT_OFFICE', name: 'Reception' };
let kiranSecondBranch = false;
const kiran = () => {
  const [a, b] = branchesNow();
  const grant = (c) => ({ roleId: receptionRole.roleId, roleName: 'Reception', centreId: c.centreId, scopeName: c.name, validFrom: '2026-11-04', editable: true });
  return { userId: id(2), personId: id(601), name: 'Kiran Reddy', username: 'e10002', loginActive: true, editable: true, grants: [grant(a), ...(kiranSecondBranch ? [grant(b)] : [])] };
};
const staffAccess = () => ({
  branches: branchesNow(), roles: [{ ...receptionRole, centreIds: branchesNow().map((c) => c.centreId) }],
  staff: [kiran(), { userId: id(1), personId: id(600), name: 'Asha Admin', username: 'e10001', loginActive: true, editable: false, lockedReason: 'You cannot change your own access', grants: [{ roleId: id(401), roleName: 'System administrator', scopeName: 'Neha Health Group', validFrom: '2026-11-04', editable: false }] }],
  recent: [{ at: '2026-11-04T05:01:00Z', byName: 'Asha Admin', personName: 'Kiran Reddy', roleName: 'Reception', scopeName: branchesNow()[0].name, on: true, senior: false }],
});
const routes = {
  'GET /v1/staff-access': staffAccess,
  'POST /v1/staff-access/staff': () => ({ user: { id: id(9), personName: 'New Person', username: 'e10099' }, temporaryPassword: 'Mock1234Password', instructions: 'Give this password to the person privately.' }),
  [`POST /v1/staff-access/${id(2)}/reset`]: () => ({ name: 'Kiran Reddy', username: 'e10002', temporaryPassword: 'Reset1234Password', instructions: 'Give this password to the person privately.' }),
  'GET /v1/me': () => me,
  'GET /v1/centres': () => centres,
  'GET /v1/departments': () => depts,
  'GET /v1/hierarchy/levels': () => [{ id: id(11), code: 'STATE', name: 'State', rank: 1, status: 'ACTIVE', version: 0 }, { id: id(12), code: 'CITY', name: 'City', rank: 2, status: 'ACTIVE', version: 0 }],
  'GET /v1/hierarchy/nodes': () => [{ id: id(21), levelCode: 'STATE', code: 'KA', name: 'Karnataka', path: `/${id(21)}/`, status: 'ACTIVE' }, { id: id(22), levelCode: 'CITY', code: 'BLR', name: 'Bengaluru', path: `/${id(21)}/${id(22)}/`, status: 'ACTIVE' }],
  'GET /v1/licence': () => ({ tenantName: 'Neha Health Group (demonstration)', licenceNo: 'LIC-DEMO', licenseeName: 'Neha Health Group (demonstration)', plan: 'DEMO', validFrom: '2026-11-01', current: true, status: 'ACTIVE', modules: ['BILLING', 'EYE_CARE', 'INVENTORY', 'LABORATORY', 'OPTICAL', 'OPTICAL_LAB', 'PHARMACY', 'RADIOLOGY'], centres: 21, maxCentres: 25 }),
  'GET /v1/legal-entities': () => [{ id: id(31), code: 'HOSP', name: 'Neha Hospitals Pvt Ltd (demo)', status: 'ACTIVE', version: 0 }],
  'GET /v1/positions': () => [{ id: id(41), code: 'OPTOMETRIST', title: 'Optometrist', category: 'ALLIED_HEALTH', status: 'ACTIVE', version: 0 }],
  'GET /v1/people': () => [{ id: id(601), givenName: 'Kiran', familyName: 'Reddy', email: 'kiran@demo.core-vijaya.invalid', demo: true, status: 'ACTIVE', version: 0 }],
  'GET /v1/users': () => [user],
  'GET /v1/me/profile': () => ({ ...profile, editable: true }),
  'PUT /v1/me/profile': () => ({ ...profile, mobile: '98450 00009', version: 1 }),
  'GET /v1/roles': () => roles,
  'GET /v1/approvals': () => pending,
  'GET /v1/permissions': () => allPerms.map((code) => ({ code, module: code.split('.')[0], description: `Permission ${code}`, tenantOnly: ['org.structure.manage', 'workforce.position.define', 'iam.role.read', 'iam.role.draft', 'iam.role.approve'].includes(code) })),
  'GET /v1/audit-events': () => [
    { id: 3, occurredAt: '2026-11-04T05:02:00Z', actorLabel: 'kiran.frontdesk', action: 'org.centre.read', objectType: 'centre', objectId: id(101), scopeType: 'CENTRE', scopeId: id(101), outcome: 'DENIED', reason: 'missing permission org.centre.read at CENTRE' },
    { id: 2, occurredAt: '2026-11-04T05:01:00Z', actorLabel: 'bala.approver', action: 'iam.assignment.approve', objectType: 'role_assignment', objectId: id(500), scopeType: 'CENTRE', scopeId: id(102), outcome: 'SUCCESS' },
  ],
};
function dynamic(method, path) {
  let m;
  if (method === 'GET' && (m = path.match(/^\/v1\/centres\/([^/]+)$/))) return centres.find((c) => c.id === m[1]) ?? { __status: 404 };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/departments$/.test(path)) return centreDepts;
  if ((method === 'GET' || method === 'PUT') && (m = path.match(/^\/v1\/centres\/([^/]+)\/profile$/))) return centreProfile(centres.find((c) => c.id === m[1]) ?? centres[0]);
  if (method === 'POST' && /^\/v1\/staff-access\/[^/]+\/switch$/.test(path)) { kiranSecondBranch = !kiranSecondBranch; return kiran(); }
  if (method === 'GET' && /^\/v1\/people\/[^/]+$/.test(path)) return { person: routes['GET /v1/people']()[0], postings: [] };
  if (method === 'GET' && /^\/v1\/people\/[^/]+\/profile$/.test(path)) return profile;
  if (method === 'PUT' && /^\/v1\/people\/[^/]+\/profile$/.test(path)) return { ...profile, version: 1 };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/establishments$/.test(path)) return [{ id: id(701), positionTitle: 'Optometrist', departmentName: 'Optometry', approvedHeadcount: 2, activePostings: 1, validFrom: '2026-11-04', version: 0 }];
  if (method === 'GET' && /^\/v1\/users\/[^/]+\/effective-access$/.test(path)) return {
    user, notes: ['Responsibilities are listed for information only; they never grant access.'],
    assignments: [{ ...pending[0], id: id(502), status: 'ACTIVE', roleName: 'Front office', scopeName: 'Jayanagar Eye Clinic' }],
    permissions: [{ permission: 'org.centre.read', description: 'View centres and their configuration', tenantOnly: false, scopes: [{ scopeType: 'CENTRE', scopeId: id(102), scopeName: 'Jayanagar Eye Clinic', viaRole: 'FRONT_OFFICE', viaAssignment: id(502) }] }],
    responsibilities: [{ id: id(801), code: 'FIRE_SAFETY_WARDEN', name: 'Fire safety warden', scopeName: 'Jayanagar Eye Clinic' }],
  };
  if (method === 'GET' && (m = path.match(/^\/v1\/roles\/([^/]+)$/))) {
    const role = roles.find((r) => r.id === m[1]) ?? roles[1];
    return { role, versions: [
      { id: id(901), roleId: role.id, versionNo: 2, status: 'PENDING_APPROVAL', changeNote: 'Add audit read', createdBy: id(3), submittedBy: id(3), permissions: ['org.centre.read', 'workforce.read', 'audit.read'], version: 1 },
      { id: id(902), roleId: role.id, versionNo: 1, status: 'PUBLISHED', changeNote: 'Initial version', permissions: ['org.centre.read', 'workforce.read'], decisionNote: 'Reviewed', version: 2 },
    ] };
  }
  if (method === 'GET' && /^\/v1\/role-versions\/[^/]+\/impact$/.test(path)) return { added: ['audit.read'], removed: [], affectedUsers: 1, affected: [{ username: 'meena.manager' }] };
  if (method === 'POST' && /^\/v1\/assignments\/[^/]+\/approve$/.test(path)) return { ...pending[0], status: 'ACTIVE' };
  if (method === 'POST' && path === '/v1/assignments') return { __status: 422, code: 'iam.assignment.self', detail: 'You cannot request access or authority for yourself', requestId: 'mock-1' };
  return undefined;
}
const types = { '.js': 'text/javascript', '.css': 'text/css', '.html': 'text/html', '.woff2': 'font/woff2', '.woff': 'font/woff', '.svg': 'image/svg+xml' };
createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  if (url.pathname === '/core-vijaya/api/logout') { signedIn = false; res.writeHead(302, { Location: '/core-vijaya/staff/signed-out' }); return res.end(); }
  if (url.pathname === '/core-vijaya/api/oauth2/authorization/keycloak') { signedIn = true; res.writeHead(302, { Location: '/core-vijaya/staff/' }); return res.end(); }
  if (url.pathname.startsWith('/core-vijaya/api/')) {
    const path = url.pathname.replace('/core-vijaya/api', '');
    if (!signedIn) { res.writeHead(401, { 'Content-Type': 'application/problem+json' }); return res.end('{"status":401}'); }
    // A test can also choose the persona per browser with a mock_persona cookie.
    const who = /(?:^|; )mock_persona=([^;]+)/.exec(req.headers.cookie ?? '')?.[1] ?? persona;
    // mock_real cookie: an organisation with real patients, where the tab can switch to test patients (ADR-0023).
    const test = req.headers['x-test-patients'] === 'on';
    const meNow = { ...(who ? personaMe(who, T) : me), ...(/mock_real=1/.test(req.headers.cookie ?? '') ? { demoTenant: false, testPatients: test, testLogin: false } : {}) };
    let sent = '';
    for await (const part of req) sent += part;
    const body = req.method === 'GET' && path === '/v1/help' ? helpFor(meNow)
      : req.method === 'GET' && path === '/v1/access-guide' ? accessGuideFor(meNow)
      : req.method === 'GET' && path === '/v1/me' ? meNow
      : setupRoute(req.method, path, url.searchParams, sent ? JSON.parse(sent) : undefined, who, req.headers["user-agent"]) ?? extraRoute(req.method, path, url.searchParams, sent ? JSON.parse(sent) : undefined, req.headers["user-agent"]) ?? diagnosticsRoute(req.method, path, url.searchParams) ?? supplyRoute(req.method, path, url.searchParams) ?? clinicRoute(req.method, path, url.searchParams) ?? routes[`${req.method} ${path}`]?.() ?? dynamic(req.method, path);
    if (body === undefined) { res.writeHead(404); return res.end('{"status":404,"code":"not-found","detail":"Not found"}'); }
    const status = body.__status ?? 200;
    res.writeHead(status, { 'Content-Type': 'application/json', 'Set-Cookie': 'XSRF-TOKEN=mock-token; Path=/core-vijaya' });
    const json = JSON.stringify(body);
    return res.end(test ? json.replaceAll('NH000000', 'TEST00') : json);
  }
  if (url.pathname.startsWith('/core-vijaya/staff')) {
    const file = url.pathname.replace(/^\/core-vijaya\/staff\/?/, '') || 'index.html';
    try {
      const data = await readFile(join(dist, file));
      res.writeHead(200, { 'Content-Type': types[extname(file)] ?? 'application/octet-stream' });
      return res.end(data);
    } catch {
      res.writeHead(200, { 'Content-Type': 'text/html' });
      return res.end(await readFile(join(dist, 'index.html')));
    }
  }
  // Public website (static), like the gateway: <name> serves <name>.html.
  let file = url.pathname.replace(/^\/core-vijaya\/?/, '') || 'index.html';
  for (const candidate of [file, `${file}.html`]) {
    try {
      const data = await readFile(join(website, candidate));
      res.writeHead(200, { 'Content-Type': types[extname(candidate)] ?? 'application/octet-stream' });
      return res.end(data);
    } catch { /* try the next */ }
  }
  res.writeHead(404, { 'Content-Type': 'text/html' });
  res.end(await readFile(join(website, '404.html')));
}).listen(port, () => console.log(`mock website on http://localhost:${port}/core-vijaya/ and staff app on /core-vijaya/staff/`));
