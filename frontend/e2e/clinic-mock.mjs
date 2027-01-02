// Synthetic eye-clinic data for the mock API (same shapes as the backend contract).
// Used with: node e2e/mock-server.mjs <port> --persona=<username>
const id = (n) => `0195f000-0000-7000-8000-${String(n).padStart(12, '0')}`;
const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
const now = new Date().toISOString();
const ago = (min) => new Date(Date.now() - min * 60_000).toISOString();

export const VEC = { id: id(150), code: 'VEC', name: 'Vijaya Eye Clinic' };

const ROLE_PERMISSIONS = {
  reception: ['org.centre.read', 'patient.read', 'patient.register', 'opd.queue.read', 'opd.appointment.manage', 'opd.checkin', 'billing.read', 'billing.charge', 'billing.collect', 'messages.send'],
  optometry: ['org.centre.read', 'patient.read', 'opd.queue.read', 'eye.clinical.read', 'eye.optometry.record'],
  doctor: ['org.centre.read', 'patient.read', 'opd.queue.read', 'eye.clinical.read', 'eye.optometry.record', 'eye.consultation.record'],
  counselling: ['org.centre.read', 'patient.read', 'opd.queue.read', 'opd.appointment.manage', 'eye.clinical.read', 'eye.counselling.record', 'eye.surgery.schedule', 'billing.read', 'insurance.read', 'insurance.manage'],
  surgeon: ['org.centre.read', 'patient.read', 'opd.queue.read', 'eye.clinical.read', 'eye.surgery.prepare', 'eye.surgery.operate'],
  director: ['org.centre.read', 'inventory.read', 'inventory.purchase.approve', 'patient.register', 'patient.merge', 'workforce.read', 'iam.assignment.read', 'patient.read', 'opd.queue.read', 'eye.clinical.read', 'billing.read', 'billing.report.read', 'billing.discount.approve', 'billing.dayclose.approve', 'audit.read'],
  pharmacist: ['org.centre.read', 'patient.read', 'pharmacy.read', 'pharmacy.dispense', 'pharmacy.return', 'inventory.read', 'billing.read', 'billing.collect'],
  opticalsales: ['org.centre.read', 'patient.read', 'eye.clinical.read', 'optical.read', 'optical.order', 'optical.deliver', 'inventory.read', 'billing.read', 'billing.collect'],
  labtech: ['org.centre.read', 'opticallab.read', 'opticallab.process', 'inventory.read'],
  storekeeper: ['org.centre.read', 'inventory.read', 'inventory.receive', 'inventory.transfer', 'inventory.adjust.request', 'inventory.purchase.request'],
  pathologist: ['org.centre.read', 'patient.read', 'lab.read', 'lab.process', 'lab.validate'],
  radiologist: ['org.centre.read', 'patient.read', 'radiology.read', 'radiology.report', 'radiology.verify'],
  clinicadmin: ['org.centre.read', 'org.centre.configure', 'org.golive.manage', 'workforce.read', 'workforce.person.manage', 'iam.user.manage', 'iam.assignment.read', 'iam.assignment.request',
    'patient.read', 'patient.register', 'patient.import', 'billing.read', 'billing.tariff.manage', 'billing.report.read'],
  accounts: ['org.centre.read', 'billing.read', 'billing.report.read', 'billing.dayclose.approve', 'billing.discount.approve', 'billing.tariff.manage', 'audit.read'],
};
const PERSONAS = {
  'kavya.admin': ['Kavya Admin', 'clinicadmin', 'Administrator', undefined],
  'priya.reception': ['Priya Sharma', 'reception', 'Receptionist', 'Reception'],
  'sunita.optometry': ['Sunita Rao', 'optometry', 'Optometrist', 'Optometry'],
  'dr.vijay': ['Vijay Kumar', 'doctor', 'Consultant ophthalmologist', 'Consultation (eye specialists)'],
  'lata.counselling': ['Lata Menon', 'counselling', 'Surgery counsellor', 'Surgery counselling'],
  'dr.arjun': ['Arjun Rao', 'surgeon', 'Ophthalmic surgeon', 'Operation theatre (OT)'],
  'shobha.accounts': ['Shobha Kulkarni', 'accounts', 'Accounts manager', 'Accounts'],
  'arvind.pharmacy': ['Arvind Bhat', 'pharmacist', 'Pharmacist', 'Pharmacy'],
  'rohit.optical': ['Rohit Shenoy', 'opticalsales', 'Optical sales executive', 'Optical shop'],
  'dinesh.lab': ['Dinesh Poojary', 'labtech', 'Edging and fitting technician', 'Optical lab (manufacturing)'],
  'nagaraj.stores': ['Nagaraj Hegde', 'storekeeper', 'Store keeper', 'Stores'],
  'sudha.lab': ['Sudha Raghavan', 'pathologist', 'Consultant pathologist', 'Laboratory'],
  'harish.radiology': ['Harish Bhat', 'radiologist', 'Consultant radiologist', 'Imaging and diagnostics'],
  'radhika.director': ['Radhika Narayan', 'director', 'Centre director', undefined],
};

export function personaMe(username, tenant) {
  const [name, role, position, dept] = PERSONAS[username];
  return {
    userId: id(1000), username, displayName: name, tenantId: tenant, tenantName: 'Neha Health Group (demonstration)', demoTenant: true,
    tenantPermissions: [], centres: [{ centreId: VEC.id, code: VEC.code, name: VEC.name, permissions: ROLE_PERMISSIONS[role] }],
    pendingApprovals: 0, responsibilities: [], postings: [{ centreId: VEC.id, centreName: VEC.name, positionTitle: position, ...(dept ? { departmentName: dept } : {}) }],
    roles: [{ roleName: `Eye clinic ${role}`, kind: 'ACCESS', scopeName: VEC.name }],
  };
}

const people = [
  ['Lakshmi', 'Narayan', 'FEMALE', 67], ['Gopal', 'Krishna', 'MALE', 72], ['Fathima', 'Begum', 'FEMALE', 58], ['Raghav', 'Shetty', 'MALE', 34],
  ['Savitri', 'Devi', 'FEMALE', 61], ['Arjun', 'Hegde', 'MALE', 19],
];
const patients = people.map(([g, f, sex, age], i) => ({
  id: id(2000 + i), uhid: `NH${String(i + 1).padStart(8, '0')}`, givenName: g, familyName: f, fullName: `${g} ${f}`, sex, ageYears: age,
  birthDateEstimated: true, mobile: `98450 1000${i + 1}`, addressLine: 'Vijayanagar, Bengaluru', city: 'Bengaluru', state: 'Karnataka', pincode: '560040',
  registeredCentreId: VEC.id, registeredCentreName: VEC.name, demo: true, status: 'ACTIVE', createdAt: now, version: 0,
}));
const P = (i) => ({ patientId: patients[i].id, patientUhid: patients[i].uhid, patientName: patients[i].fullName, patientSex: patients[i].sex, patientAge: patients[i].ageYears, patientMobile: patients[i].mobile });
const doctors = [
  { personId: id(3001), name: 'Vijay Kumar', positionTitle: 'Consultant ophthalmologist', departmentCode: 'OPHTHALMOLOGY', departmentName: 'Consultation (eye specialists)' },
  { personId: id(3002), name: 'Meera Nair', positionTitle: 'Associate ophthalmologist', departmentCode: 'OPHTHALMOLOGY', departmentName: 'Consultation (eye specialists)' },
  { personId: id(3003), name: 'Arjun Rao', positionTitle: 'Ophthalmic surgeon', departmentCode: 'SURGERY_DAYCARE', departmentName: 'Operation theatre (OT)' },
];
const inDays = (n) => new Date(Date.parse(today) + n * 86400000).toISOString().slice(0, 10);
const stages = ['COMPLETED', 'CHECKOUT', 'COUNSELLING', 'CONSULTATION', 'OPTOMETRY', 'OPTOMETRY'];
const visits = stages.map((stage, i) => ({
  id: id(4000 + i), centreId: VEC.id, centreName: VEC.name, ...P(i), visitDate: today, tokenNo: i + 1, visitType: 'NEW',
  chiefComplaint: ['Difficulty seeing the board', 'Glaucoma check', 'Dim vision in the right eye', 'Headache while reading', 'Itching', 'Floaters'][i],
  consultantPersonId: doctors[i % 2].personId, consultantName: doctors[i % 2].name, stage, checkedInAt: ago(120 - i * 15),
  optometryDoneAt: i < 4 ? ago(90 - i * 10) : undefined, consultationDoneAt: i < 3 ? ago(60 - i * 10) : undefined, completedAt: i === 0 ? ago(20) : undefined,
  waitingMinutes: stage === 'COMPLETED' ? undefined : 10 + i * 7, surgeryAdvised: i === 2, paymentDue: i === 4, followUpOn: i < 2 ? inDays(7) : undefined, version: 2,
}));
const optometry = { visitId: visits[2].id, ucvaRe: '6/60', ucvaLe: '6/12', sphRe: 1, cylRe: -0.75, axisRe: 90, bcvaRe: '6/36', sphLe: 0.75, cylLe: -0.5, axisLe: 85, bcvaLe: '6/9', iopRe: 16, iopLe: 15, iopMethod: 'NCT', recordedByName: 'Sunita Rao', recordedAt: ago(80), version: 1 };
const consultation = { visitId: visits[2].id, history: 'Dim vision six months', anteriorSegmentRe: 'Lens opacity', diagnosis: 'Immature senile cataract, right eye', diagnosisCode: 'H25.1', diagnosisEye: 'RE', glassesPrescribed: false, advice: 'Cataract surgery advised', surgeryAdvised: true, surgeryProcedure: 'Phacoemulsification with foldable IOL', surgeryEye: 'RE', surgeryUrgency: 'ROUTINE', consultantName: 'Vijay Kumar', recordedByName: 'Vijay Kumar', recordedAt: ago(50), version: 1 };
const surgeryBase = { centreId: VEC.id, eye: 'RE', urgency: 'ROUTINE', advisedByName: 'Vijay Kumar', diagnosis: 'Immature senile cataract, right eye', consentSigned: false, siteMarked: false, fitnessCleared: false, biometryDone: false, pupilDilated: false, createdAt: now, version: 1 };
const surgeries = [
  { ...surgeryBase, id: id(5001), ...P(2), visitId: visits[2].id, procedureName: 'Phacoemulsification with foldable IOL', status: 'ADVISED' },
  { ...surgeryBase, id: id(5002), ...P(1), visitId: visits[1].id, procedureName: 'Phacoemulsification with foldable IOL', status: 'READY', surgeryDate: today, slotTime: '14:00:00', otRoom: 'OT 1', surgeonPersonId: id(3003), surgeonName: 'Arjun Rao', packageItemId: id(6010), packageName: 'Cataract surgery: phaco with monofocal IOL', estimatedCost: 28000, paymentPlan: 'INSURANCE', insurerName: 'Star Health (demo)', consentSigned: true, siteMarked: true, fitnessCleared: true, biometryDone: true, iolPower: '+21.5 D', preparedByName: 'Mary Joseph', preparedAt: ago(30) },
  { ...surgeryBase, id: id(5003), ...P(3), visitId: visits[3].id, procedureName: 'Phacoemulsification with toric IOL', eye: 'LE', status: 'SCHEDULED', surgeryDate: today, slotTime: '15:00:00', otRoom: 'OT 1', surgeonPersonId: id(3003), surgeonName: 'Arjun Rao', packageName: 'Cataract surgery: phaco with premium toric IOL', estimatedCost: 55000 },
];
const tariff = [
  ['CONSULT_NEW', 'Consultation, new patient', 'CONSULTATION', 600], ['CONSULT_REVIEW', 'Consultation, review', 'CONSULTATION', 300], ['REFRACTION', 'Refraction and vision assessment', 'INVESTIGATION', 250],
  ['OCT_MACULA', 'OCT macula', 'INVESTIGATION', 1500], ['PKG_PHACO_MONOFOCAL', 'Cataract surgery: phaco with monofocal IOL', 'SURGERY_PACKAGE', 28000],
].map(([code, name, category, price], i) => ({ id: id(6000 + i * 10), centreId: VEC.id, code, name, category, price, gstRate: 0, status: 'ACTIVE', version: 0 }));
const bill = { id: id(7001), centreId: VEC.id, centreName: VEC.name, ...P(1), billNo: 'VEC/2026-27/000002', billDate: today, visitRef: visits[1].id, status: 'OPEN', grossAmount: 2300, taxAmount: 0, discountAmount: 0, netAmount: 2300, paidAmount: 0, balance: 2300, discountStatus: 'NONE', createdByName: 'Priya Sharma', createdAt: ago(10), version: 0 };
const pendingBill = { ...bill, id: id(7002), ...P(0), billNo: 'VEC/2026-27/000003', visitRef: visits[0].id, discountRequested: 300, discountReason: 'Senior citizen concession', discountStatus: 'PENDING', discountRequestedByName: 'Priya Sharma' };
const board = { centreId: VEC.id, date: today, appointmentsBooked: 4, appointmentsArrived: 6, appointmentsCancelled: 1, visits: 6, waitingOptometry: 2, waitingConsultation: 1, waitingCounselling: 1, waitingCheckout: 1, completed: 1, cancelled: 0, averageWaitMinutes: 24, longestWaitMinutes: 45, newPatients: 6, surgeriesAdvised: 1, surgeriesToSchedule: 0, surgeriesToday: 2, surgeriesReadyToday: 1, surgeriesCompletedToday: 0, surgeriesUpcoming: 0 };

// ---------------------------------------------------------------- pharmacy, optical, inventory
const stores = [
  { id: id(8001), centreId: VEC.id, centreName: VEC.name, code: 'PHARM', name: 'Pharmacy', storeType: 'PHARMACY', status: 'ACTIVE', version: 0 },
  { id: id(8002), centreId: VEC.id, centreName: VEC.name, code: 'OPTICAL', name: 'Optical shop', storeType: 'OPTICAL', status: 'ACTIVE', version: 0 },
  { id: id(8003), centreId: VEC.id, centreName: VEC.name, code: 'OPTLAB', name: 'Optical lab', storeType: 'OPTICAL_LAB', status: 'ACTIVE', version: 0 },
];
const items = [
  { id: id(8101), code: 'MOXI-ED', name: 'Moxifloxacin 0.5% eye drops, 5 ml', category: 'DRUG', unit: 'bottle', gstRate: 5, mrp: 150, genericName: 'Moxifloxacin', schedule: 'H', dosageForm: 'Eye drops', status: 'ACTIVE', reorderLevel: 10, version: 0 },
  { id: id(8102), code: 'CMC-ED', name: 'Carboxymethylcellulose 0.5% lubricant eye drops, 10 ml', category: 'DRUG', unit: 'bottle', gstRate: 5, mrp: 180, schedule: 'OTC', dosageForm: 'Eye drops', status: 'ACTIVE', reorderLevel: 10, version: 0 },
  { id: id(8103), code: 'FR-TITAN-01', name: 'Titanium full-rim frame, black, 52-18', category: 'FRAME', unit: 'piece', gstRate: 5, mrp: 2500, status: 'ACTIVE', reorderLevel: 2, version: 0 },
  { id: id(8104), code: 'LN-SV160-BLUE', name: 'Single vision 1.60, blue-cut coating (pair)', category: 'SPECTACLE_LENS', unit: 'pair', gstRate: 5, mrp: 2400, lensType: 'SINGLE_VISION', lensIndex: 1.6, status: 'ACTIVE', reorderLevel: 0, version: 0 },
  { id: id(8105), code: 'BL-160-SV', name: 'Semi-finished lens blank 1.60, single vision', category: 'LENS_BLANK', unit: 'piece', gstRate: 5, mrp: 260, status: 'ACTIVE', reorderLevel: 2, version: 0 },
];
const batch = (n, store, item, no, exp, qty) => ({ id: id(n), storeId: store.id, itemId: item.id, itemCode: item.code, itemName: item.name, category: item.category, batchNo: no, expiryDate: exp, mrp: item.mrp, unitCost: Math.round(item.mrp * 0.62), qtyOnHand: qty, receivedAt: now });
const soon = new Date(Date.now() + 40 * 86400000).toISOString().slice(0, 10);
const later = new Date(Date.now() + 600 * 86400000).toISOString().slice(0, 10);
const batchList = [batch(8201, stores[0], items[0], 'B271A', soon, 9), batch(8202, stores[0], items[0], 'B271B', later, 40), batch(8203, stores[0], items[1], 'B533B', later, 39),
  batch(8204, stores[1], items[2], 'FR2611', null, 5), batch(8205, stores[2], items[4], 'BK2611', null, 38)];
const stockLines = (store) => items.filter((i) => batchList.some((b) => b.storeId === store && b.itemId === i.id)).map((i) => {
  const bs = batchList.filter((b) => b.storeId === store && b.itemId === i.id);
  const q = bs.reduce((n, b) => n + b.qtyOnHand, 0);
  return { itemId: i.id, itemCode: i.code, itemName: i.name, category: i.category, unit: i.unit, quantity: q, batches: bs.length, nearestExpiry: bs.map((b) => b.expiryDate).filter(Boolean).sort()[0], reorderLevel: i.reorderLevel, belowReorder: q <= i.reorderLevel, stockValue: bs.reduce((n, b) => n + b.qtyOnHand * b.unitCost, 0) };
});
const rx = { id: id(8301), centreId: VEC.id, ...P(1), patientName: patients[1].fullName, visitRef: visits[1].id, prescriptionNo: 'VEC/RX/2026-27/000002', status: 'OPEN', prescribedByName: 'Vijay Kumar', prescribedAt: ago(30), version: 0,
  lines: [{ id: id(8311), itemId: items[0].id, itemCode: items[0].code, itemName: items[0].name, schedule: 'H', dose: '1 drop', frequency: 'twice a day', durationDays: 30, eye: 'BE', route: 'TOPICAL', quantity: 1, dispensedQty: 0 }] };
const sale = { id: id(8401), centreId: VEC.id, storeId: stores[0].id, storeName: 'Pharmacy', saleNo: 'VEC/PH/2026-27/000001', ...P(0), prescriptionNo: undefined, billId: bill.id, billNo: 'VEC/2026-27/000004', billStatus: 'OPEN', totalAmount: 205, returnedAmount: 0, soldByName: 'Arvind Bhat', soldAt: ago(20),
  lines: [{ id: id(8411), itemId: items[1].id, itemCode: items[1].code, itemName: items[1].name, batchNo: 'B533B', expiryDate: later, quantity: 1, mrp: 180, gstRate: 5, amount: 180, returnedQty: 0 }] };
const order = (n, i, status, extra) => ({ id: id(n), centreId: VEC.id, storeId: stores[1].id, orderNo: `VEC/OPT/2026-27/00000${n % 10}`, ...P(i), sphRe: -2.25, cylRe: -0.5, axisRe: 90, sphLe: -2, pdRe: 32, pdLe: 31.5, lensType: 'SINGLE_VISION', lensIndex: 1.6,
  frameSource: 'STOCK', frameName: items[2].name, lensSource: 'LAB', lensName: items[3].name, framePrice: 2500, lensPrice: 2400, totalAmount: 4900, billId: bill.id, billNo: 'VEC/2026-27/000005', billStatus: 'OPEN', billBalance: 4900, promisedDate: today, status, orderedByName: 'Rohit Shenoy', orderedAt: ago(200), version: 1, ...extra });
const orders = [order(8501, 3, 'READY', { labJobStatus: 'DISPATCHED' }), order(8502, 4, 'IN_LAB', { labJobStatus: 'SURFACING' })];
const job = (n, o, status) => ({ id: id(n), labCentreId: VEC.id, labCentreName: VEC.name, labStoreId: stores[2].id, jobNo: `VEC/LAB/2026-27/00000${n % 10}`, orderId: o.id, orderNo: o.orderNo, shopCentreName: VEC.name, patientName: o.patientName,
  specification: { orderNo: o.orderNo, right: { sph: -2.25, cyl: -0.5, axis: 90 }, left: { sph: -2 }, pdRight: 32, pdLeft: 31.5, lens: items[3].name, frame: items[2].name }, status, remakeCount: 0, receivedAt: ago(180), version: 2, events: [{ toStatus: 'RECEIVED', actorName: 'Rohit Shenoy', at: ago(180), note: `From order ${o.orderNo}` }] });
const jobs = [job(8601, orders[1], 'SURFACING'), job(8602, orders[0], 'FITTING')];

// ---------------------------------------------------------------- laboratory and imaging
const dxBase = (n, i, kind, test, status, extra) => ({ id: id(n), centreId: VEC.id, requestNo: 'VECDX2627000001', accessionNo: `VEC${kind === 'LAB' ? 'LB' : 'RD'}2627${String(n).padStart(6, '0')}`,
  ...P(i), kind, testName: test, priority: 'ROUTINE', status, billNo: 'VEC/2026-27/000007', billStatus: 'OPEN', orderedByName: 'Vijay Kumar', orderedAt: ago(90), hasCritical: false, released: false, version: 3, results: [], ...extra });
const dxOrders = [
  dxBase(9001, 0, 'LAB', 'Fasting blood sugar', 'RESULTED', { testCode: 'FBS', sampleType: 'PLASMA', resultByName: 'Mallikarjun Patil', resultAt: ago(20),
    results: [{ parameterId: id(9101), code: 'GLU', name: 'Glucose, fasting', unit: 'mg/dL', loincCode: '1558-6', valueNumeric: 168, flag: 'H', reference: '70 – 100' }] }),
  dxBase(9002, 1, 'LAB', 'Random blood sugar', 'RESULTED', { testCode: 'RBS', hasCritical: true, results: [{ parameterId: id(9102), code: 'GLU', name: 'Glucose, random', unit: 'mg/dL', valueNumeric: 462, flag: 'HH', reference: '70 – 140' }] }),
  dxBase(9003, 2, 'LAB', 'Urine routine examination', 'ORDERED', { testCode: 'URINE' }),
  dxBase(9004, 0, 'IMAGING', 'Chest X-ray PA (pre-operative)', 'VERIFIED', { testCode: 'CXR', modality: 'DX', released: true, studyInstanceUid: '2.25.1234', viewerUrl: '/core-vijaya/api/pacs/ohif/viewer?StudyInstanceUIDs=2.25.1234', findings: 'Lung fields are clear.', impression: 'Normal chest radiograph.', reportedByName: 'Harish Bhat', verifiedByName: 'Harish Bhat', verifiedAt: ago(10) }),
  dxBase(9005, 1, 'IMAGING', 'OCT macula', 'ACQUIRED', { testCode: 'OCTMAC', modality: 'OPT', studyInstanceUid: '2.25.5678', imageCount: 6, viewerUrl: '/core-vijaya/api/pacs/ohif/viewer?StudyInstanceUIDs=2.25.5678', performedByName: 'Vinod Gowda', performedAt: ago(40) }),
];

export function diagnosticsRoute(method, path, query) {
  let m;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/diagnostic-orders$/.test(path)) return dxOrders.filter((o) => o.kind === query.get('kind'));
  if (method === 'GET' && /^\/v1\/patients\/[^/]+\/diagnostic-orders$/.test(path)) return dxOrders;
  if (method === 'GET' && (m = path.match(/^\/v1\/diagnostic-orders\/([^/]+)$/))) return dxOrders.find((o) => o.id === m[1]) ?? dxOrders[0];
  if (method === 'POST' && (m = path.match(/^\/v1\/diagnostic-orders\/([^/]+)\/validate$/))) return { ...(dxOrders.find((o) => o.id === m[1]) ?? dxOrders[0]), status: 'VALIDATED', released: true };
  if (method === 'GET' && path === '/v1/diagnostics/catalogue') return { labTests: [], procedures: [] };
  return undefined;
}

// Phase 10: kept in memory per browser
const extra = new Map();
const mine = (agent) => { if (!extra.has(agent)) extra.set(agent, { allergies: [], suppliers: [], orders: [], payers: [], claims: [], events: [], sent: [] }); return extra.get(agent); };
export function extraRoute(method, path, query, body, agent) {
  const x = mine(agent);
  let m;
  if (/\/allergies$/.test(path)) {
    if (method === 'POST') x.allergies = [...x.allergies.filter((a) => a.kind !== 'NONE_KNOWN'), { id: `al${x.allergies.length}`, name: 'No known allergy', ...body }];
    return x.allergies;
  }
  if ((m = path.match(/\/allergies\/([^/]+)\/end$/))) return (x.allergies = x.allergies.filter((a) => a.id !== m[1]));
  if (path === '/v1/inventory/suppliers') { if (method === 'GET') return x.suppliers; x.suppliers = [...x.suppliers, { id: id(8800 + x.suppliers.length), version: 0, ...body }]; return x.suppliers.at(-1); }
  if (/\/purchase-orders$/.test(path)) {
    if (method === 'GET') return x.orders;
    x.orders = [{ id: id(8850), storeId: body.storeId, storeName: 'Pharmacy', supplierName: x.suppliers[0]?.name, orderNo: 'VJN/PO/000001', status: 'PENDING', requestedByName: 'Nagaraj Hegde', requestedAt: ago(1), version: 0,
      totalCost: body.lines.reduce((n, l) => n + l.quantity * l.unitCost, 0), lines: body.lines.map((l) => ({ ...l, receivedQty: 0, unit: 'bottle', itemCode: 'MOXI-ED', itemName: items.find((i) => i.id === l.itemId)?.name })) }];
    return x.orders[0];
  }
  if (/\/purchase-orders\/[^/]+\/decide$/.test(path)) { x.orders = x.orders.map((o) => ({ ...o, status: body.approve ? 'APPROVED' : 'REJECTED', version: 1 })); return x.orders[0]; }
  if (path === '/v1/inventory/receipts') { if (body?.purchaseOrderId) x.orders = x.orders.map((o) => ({ ...o, status: 'RECEIVED', lines: o.lines.map((l) => ({ ...l, receivedQty: l.quantity })) })); return { receiptNo: 'VJN/GRN/000001' }; }
  if (path === '/v1/insurance/payers') { if (method === 'GET') return x.payers; x.payers = [...x.payers, { id: id(8900 + x.payers.length), version: 0, ...body }]; return x.payers.at(-1); }
  if (/\/centres\/[^/]+\/claims$/.test(path)) {
    if (method === 'GET') return x.claims;
    x.claims = [{ id: id(8950), patientName: patients[0].fullName, patientUhid: patients[0].uhid, payerName: x.payers[0]?.name, version: 0, ...body }]; x.events = [{ status: body.status, byName: 'Lata Menon', at: ago(1), amount: body.askedAmount }];
    return { claim: x.claims[0], events: x.events };
  }
  if (/^\/v1\/claims\/[^/]+\/move$/.test(path)) { x.claims = [{ ...x.claims[0], status: body.status, approvedAmount: body.status === 'PREAUTH_APPROVED' ? body.amount : x.claims[0].approvedAmount, version: 1 }]; x.events.push({ status: body.status, amount: body.amount, byName: 'Lata Menon', at: ago(0) }); }
  if (/^\/v1\/claims\//.test(path)) return { claim: x.claims[0], events: x.events };
  if (/\/reminders$/.test(path)) return [
    { kind: 'APPOINTMENT', sourceRef: 'r1', ...P(0), patientName: patients[0].fullName, mobile: '98450 00001', date: query.get('day'), time: '17:30', consent: 'YES', text: 'Dear Lakshmi, see you tomorrow.', ...(x.sent.includes('r1') ? { lastChannel: 'WHATSAPP', lastSentAt: ago(0) } : {}) },
    { kind: 'FOLLOW_UP', sourceRef: 'r2', ...P(1), patientName: patients[1].fullName, mobile: '9845000002', date: query.get('day'), consent: 'NOT_ASKED', text: 'Dear patient' }];
  if (/\/reminders\/sent$/.test(path)) { x.sent.push(body.sourceRef); return {}; }
  if (/\/message-templates$/.test(path)) return [{ kind: 'APPOINTMENT', body: 'Dear {name}, {date}' }, { kind: 'FOLLOW_UP', body: 'Dear {name}, {date}' }];
  return undefined;
}

export function supplyRoute(method, path, query) {
  let m;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/stores$/.test(path)) return stores;
  if (method === 'GET' && (m = path.match(/^\/v1\/stores\/([^/]+)\/stock$/))) return stockLines(m[1]);
  if (method === 'GET' && (m = path.match(/^\/v1\/stores\/([^/]+)\/batches$/))) return batchList.filter((b) => b.storeId === m[1] && (!query.get('itemId') || b.itemId === query.get('itemId')));
  if (method === 'GET' && /^\/v1\/stores\/[^/]+\/movements$/.test(path)) return [];
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/expiring$/.test(path)) return batchList.filter((b) => b.expiryDate === soon);
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/(receipts|transfers)$/.test(path)) return [];
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/adjustments$/.test(path)) return [{ id: id(8701), storeId: stores[0].id, storeName: 'Pharmacy', batchId: batchList[1].id, itemCode: items[0].code, itemName: items[0].name, batchNo: 'B271B', quantity: -1, reason: 'DAMAGED', note: 'Bottle cracked on the shelf', status: 'PENDING', requestedByName: 'Nagaraj Hegde', requestedAt: ago(60), version: 0 }];
  if (method === 'GET' && path === '/v1/inventory/items') return items.filter((i) => !query.get('category') || i.category === query.get('category'));
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/prescriptions$/.test(path)) return [rx];
  if (method === 'GET' && /^\/v1\/patients\/[^/]+\/prescriptions$/.test(path)) return [rx];
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/pharmacy-sales$/.test(path)) return [sale];
  if (method === 'POST' && path === '/v1/pharmacy/sales') return { ...sale, id: id(8402), saleNo: 'VEC/PH/2026-27/000002', ...P(1), prescriptionId: rx.id, prescriptionNo: rx.prescriptionNo, totalAmount: 150, lines: [{ ...sale.lines[0], itemName: items[0].name, batchNo: 'B271A', mrp: 150, amount: 150 }] };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/spectacle-orders$/.test(path)) return orders;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/lab-jobs$/.test(path)) return jobs;
  if (method === 'GET' && (m = path.match(/^\/v1\/lab-jobs\/([^/]+)$/))) return jobs.find((j) => j.id === m[1]) ?? jobs[0];
  if (method === 'POST' && (m = path.match(/^\/v1\/lab-jobs\/([^/]+)\/advance$/))) return { ...(jobs.find((j) => j.id === m[1]) ?? jobs[0]), status: 'QC' };
  return undefined;
}

let refundStep = 0;
let corrected = false;
const consents = [];

export function clinicRoute(method, path, query) {
  let m;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/clinic-board$/.test(path)) return board;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/clinicians$/.test(path)) return doctors.filter((d) => !query.get('department') || d.departmentCode === query.get('department'));
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/appointments$/.test(path)) return [
    { id: id(4500), centreId: VEC.id, ...P(4), appointmentDate: today, slotTime: '15:00:00', visitType: 'NEW', source: 'PHONE', consultantName: 'Vijay Kumar', consultantPersonId: id(3001), status: 'BOOKED', createdByName: 'Priya Sharma', version: 0 },
    { id: id(4501), centreId: VEC.id, ...P(0), appointmentDate: today, slotTime: '09:00:00', visitType: 'NEW', source: 'ONLINE', consultantName: 'Vijay Kumar', status: 'CHECKED_IN', visitId: visits[0].id, createdByName: 'Priya Sharma', version: 1 },
  ];
  if (method === 'POST' && /^\/v1\/appointments\/[^/]+\/check-in$/.test(path)) return { ...visits[4], tokenNo: 7, patientName: patients[4].fullName };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/visits$/.test(path)) return visits.filter((v) => !query.get('stage') || v.stage === query.get('stage'));
  if ((m = path.match(/^\/v1\/visits\/([^/]+)$/)) && method === 'GET') {
    const v = visits.find((x) => x.id === m[1]) ?? visits[2];
    return { visit: v, clinicalVisible: true, optometry: v.id === visits[2].id ? optometry : undefined, consultation: v.id === visits[2].id ? consultation : undefined,
      surgery: v.id === visits[2].id ? surgeries[0] : undefined, bills: v.id === visits[1].id ? [bill] : [], previousVisits: [],
      corrections: corrected && v.id === visits[2].id ? [{ id: id(4900), section: 'CONSULTATION', reason: 'Wrong advice', correctedByName: 'Vijay Kumar', correctedAt: now, changes: [{ field: 'advice', before: 'Old advice', after: 'New advice' }] }] : [] };
  }
  if (method === 'GET' && (m = path.match(/^\/v1\/visits\/([^/]+)\/patient-copy$/))) return {
    visit: visits.find((x) => x.id === m[1]) ?? visits[0], diagnosis: 'Myopia, both eyes', advice: 'Wear glasses for distance', glassesPrescribed: true,
    medications: 'Carboxymethylcellulose 0.5% eye drops | 1 drop | Both eyes | four times a day | 1 month\nWarm compress at night',
    refraction: { ...optometry, sphRe: -1.25, cylRe: -0.75, axisRe: 90, addRe: 1.5, bcvaRe: '6/6', sphLe: 0, cylLe: undefined, axisLe: undefined, addLe: 1.5, bcvaLe: '6/6' },
    doctorTitle: 'Dr.', doctorName: 'Vijay Kumar', doctorQualification: 'MBBS, MS (Ophthalmology)', doctorRegistrationNo: 'KMC 00000' };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/follow-ups$/.test(path)) return [
    { visitId: id(4700), ...P(3), visitDate: inDays(-12), dueOn: inDays(-5), consultantPersonId: id(3001), consultantName: 'Vijay Kumar' },
    { visitId: id(4701), ...P(0), visitDate: today, dueOn: inDays(7), consultantPersonId: id(3001), consultantName: 'Vijay Kumar' },
  ];
  if (method === 'POST' && /^\/v1\/centres\/[^/]+\/appointments$/.test(path)) return { id: id(4502), ...P(3), status: 'BOOKED', version: 0 };
  if (method === 'PUT' && (m = path.match(/^\/v1\/visits\/([^/]+)\/consultation$/))) {
    const v = visits.find((x) => x.id === m[1]) ?? visits[3];
    return { visit: { ...v, stage: 'CHECKOUT', consultationDoneAt: now }, clinicalVisible: true, consultation: { ...consultation, visitId: v.id, surgeryAdvised: false }, bills: [], previousVisits: [] };
  }
  if (method === 'PUT' && (m = path.match(/^\/v1\/visits\/([^/]+)\/optometry$/))) {
    const v = visits.find((x) => x.id === m[1]) ?? visits[4];
    return { visit: { ...v, stage: 'CONSULTATION' }, clinicalVisible: true, optometry: { ...optometry, visitId: v.id }, bills: [], previousVisits: [] };
  }
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/surgeries$/.test(path)) {
    const view = query.get('view');
    return surgeries.filter((s) => (view === 'COUNSELLING' ? s.status === 'ADVISED' : view === 'OT_LIST' ? s.surgeryDate === today : view === 'UPCOMING' ? ['SCHEDULED', 'READY'].includes(s.status) : view === 'SCHEDULING' ? s.status === 'ACCEPTED' : true));
  }
  if (method === 'GET' && (m = path.match(/^\/v1\/surgeries\/([^/]+)$/))) return surgeries.find((s) => s.id === m[1]) ?? surgeries[0];
  if (method === 'GET' && /^\/v1\/surgeries\/[^/]+\/bills$/.test(path)) return [];
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/tariff$/.test(path)) return tariff;
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/collections$/.test(path)) return {
    centreId: VEC.id, from: today, to: today, billed: 41250, discounts: 300, collected: 38950, outstanding: 25300, bills: 9, pendingDiscounts: 1,
    byMode: [{ label: 'INSURANCE', amount: 28000, count: 1 }, { label: 'CASH', amount: 7350, count: 4 }, { label: 'UPI', amount: 1700, count: 2 }, { label: 'CARD', amount: 1900, count: 1 }],
    byCategory: [{ label: 'SURGERY_PACKAGE', amount: 33000, count: 2 }, { label: 'CONSULTATION', amount: 4200, count: 7 }, { label: 'INVESTIGATION', amount: 4050, count: 8 }],
    byDay: [{ date: today, billed: 40950, collected: 38950, bills: 9 }], byCollector: [{ label: 'Priya Sharma', amount: 38950, count: 8 }],
    outstandingBills: [bill, pendingBill],
  };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/bills$/.test(path)) return [bill, pendingBill];
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/discounts\/pending$/.test(path)) return [pendingBill];
  if (method === 'POST' && /^\/v1\/bills\/[^/]+\/discount\/decision$/.test(path)) return { bill: { ...pendingBill, discountStatus: 'APPROVED', discountAmount: 300 }, lines: [], payments: [] };
  // One paid bill whose refund moves through its three steps.
  const paidBill = () => ({ ...bill, id: id(7900), billNo: 'VEC/26-27/000009', status: 'PAID', grossAmount: 850, taxAmount: 0, netAmount: refundStep >= 2 ? 600 : 850, creditedAmount: refundStep >= 2 ? 250 : 0,
    paidAmount: refundStep >= 3 ? 600 : 850, balance: refundStep === 2 ? -250 : 0, discountStatus: 'NONE', version: refundStep });
  const note = () => ({ id: id(7950), centreId: VEC.id, billId: id(7900), billNo: 'VEC/26-27/000009', billDate: today, patientName: paidBill().patientName, patientUhid: paidBill().patientUhid, amount: 250, reason: 'Test was not done',
    requestedByName: 'Priya Sharma', requestedAt: now, status: refundStep >= 2 ? 'APPROVED' : 'REQUESTED', creditNoteNo: refundStep >= 2 ? 'VEC/C26-27/00001' : undefined, issueDate: refundStep >= 2 ? today : undefined });
  const paidDetail = () => ({ bill: paidBill(), documentTitle: 'Bill of supply', taxes: [{ gstRate: 0, taxable: 850, cgst: 0, sgst: 0, total: 850 }], creditNotes: refundStep ? [note()] : [],
    lines: [{ id: id(7901), description: 'Consultation, new patient', hsnSac: '9993', quantity: 1, unitPrice: 600, gstRate: 0, amount: 600, taxAmount: 0 }, { id: id(7902), description: 'Refraction', hsnSac: '9993', quantity: 1, unitPrice: 250, gstRate: 0, amount: 250, taxAmount: 0 }],
    payments: [{ id: id(7910), mode: 'CASH', amount: 850, businessDate: today, receivedByName: 'Priya Sharma', receivedAt: now, refund: false }, ...(refundStep >= 3 ? [{ id: id(7911), mode: 'CASH', amount: -250, businessDate: today, receivedByName: 'Priya Sharma', receivedAt: now, refund: true }] : [])] });
  if (path === `/v1/bills/${id(7900)}`) { if (query.get('reset')) refundStep = 0; return paidDetail(); }
  if (method === 'POST' && path === `/v1/bills/${id(7900)}/credit-notes`) { refundStep = 1; return paidDetail(); }
  if (method === 'POST' && path === `/v1/credit-notes/${id(7950)}/decision`) { refundStep = 2; return note(); }
  if (method === 'POST' && path === `/v1/bills/${id(7900)}/refund`) { refundStep = 3; return paidDetail(); }
  if (method === 'GET' && path === `/v1/credit-notes/${id(7950)}`) return { creditNote: note(), taxes: [] };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/credit-notes$/.test(path)) return refundStep ? [note()] : [];
  if (method === 'GET' && path === '/v1/reports/branches') return { from: today, to: today,
    branches: [{ centreId: id(101), centreName: 'Vijayanagar', bills: 40, billed: 30000, discounts: 500, credits: 250, collected: 28000, refunded: 250, outstanding: 1500 },
      { centreId: id(102), centreName: 'Nagadevanahalli', bills: 20, billed: 15000, discounts: 0, credits: 0, collected: 15000, refunded: 0, outstanding: 0 }],
    gst: [{ centreId: id(101), centreName: 'Vijayanagar', gstRate: 0, taxable: 29250, cgst: 0, sgst: 0, total: 29250 }, { centreId: id(102), centreName: 'Nagadevanahalli', gstRate: 0, taxable: 15000, cgst: 0, sgst: 0, total: 15000 }] };
  if (method === 'GET' && path === '/v1/reports/branch-activity') return [{ centreId: id(101), centreName: 'Vijayanagar', visits: 41, newConsultations: 20, surgeries: 3, cancelledVisits: 1, noShows: 2 }, { centreId: id(102), centreName: 'Nagadevanahalli', visits: 22, newConsultations: 12, surgeries: 1, cancelledVisits: 0, noShows: 1 }];
  if (method === 'GET' && /^\/v1\/patients\/[^/]+\/duplicates$/.test(path)) return [patients[1]];
  if (method === 'POST' && /^\/v1\/patients\/[^/]+\/merge$/.test(path)) return patients[0];
  if (/^\/v1\/patients\/[^/]+\/consents$/.test(path)) { if (method === 'POST') consents.unshift({ id: id(7990), kind: 'CARE_AND_RECORDS', granted: true, method: 'SIGNED_PAPER', recordedByName: 'Priya Sharma', recordedAt: now }); return consents; }
  if (method === 'POST' && (m = path.match(/^\/v1\/visits\/([^/]+)\/consultation\/correct$/))) {
    corrected = true;
    return { visit: visits[2], clinicalVisible: true, bills: [], previousVisits: [], corrections: [] };
  }
  if (method === 'GET' && (m = path.match(/^\/v1\/bills\/([^/]+)$/))) {
    const b = m[1] === pendingBill.id ? pendingBill : bill;
    return { bill: b, lines: [{ id: id(7101), tariffItemId: tariff[0].id, description: 'Consultation, new patient', category: 'CONSULTATION', quantity: 1, unitPrice: 600, gstRate: 0, amount: 600, taxAmount: 0 }], payments: [] };
  }
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/day-closes\/preview$/.test(path)) return { businessDate: today, systemCash: 7350, systemCard: 1900, systemUpi: 1700, systemOther: 28000, payments: 8 };
  if (method === 'GET' && /^\/v1\/centres\/[^/]+\/day-closes$/.test(path)) return [];
  if (method === 'GET' && path === '/v1/patients') return patients.filter((p) => !query.get('q') || `${p.fullName} ${p.uhid} ${p.mobile}`.toLowerCase().includes(query.get('q').toLowerCase()));
  if (method === 'GET' && (m = path.match(/^\/v1\/patients\/([^/]+)$/))) return patients.find((p) => p.id === m[1]) ?? patients[0];
  if (method === 'GET' && /^\/v1\/patients\/[^/]+\/eye-history$/.test(path)) return { patientId: patients[2].id, clinicalVisible: true, visits: [{ visit: visits[2], diagnosis: consultation.diagnosis, diagnosisCode: 'H25.1', bcvaRe: '6/36', bcvaLe: '6/9', iopRe: 16, iopLe: 15 }], surgeries: [surgeries[0]], upcomingAppointments: [] };
  if (method === 'GET' && /^\/v1\/patients\/[^/]+\/bills$/.test(path)) return [bill];
  return undefined;
}
