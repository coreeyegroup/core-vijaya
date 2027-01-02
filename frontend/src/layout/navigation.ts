export interface NavItem {
  to: string;
  label: string;
  /** Shown only if the permission is held at some scope; the server still checks every action. */
  permission?: string;
  anyOf?: string[];
  /** Rarely used set-up screens, shown under "More". */
  advanced?: boolean;
  group: 'Workspace' | 'Clinic' | 'Diagnostics' | 'Pharmacy and optical' | 'Organisation' | 'People' | 'Access' | 'Help';
}

export const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Overview', group: 'Workspace' },
  { to: '/activity', label: 'Centre activity', anyOf: ['eye.clinical.read', 'billing.report.read', 'workforce.read'], group: 'Clinic' },
  { to: '/reception', label: 'Reception desk', anyOf: ['opd.checkin', 'opd.appointment.manage'], group: 'Clinic' },
  { to: '/optometry', label: 'Optometry', permission: 'eye.optometry.record', group: 'Clinic' },
  { to: '/consultation', label: 'Consultation', permission: 'eye.consultation.record', group: 'Clinic' },
  { to: '/counselling', label: 'Surgery counselling', anyOf: ['eye.counselling.record', 'eye.surgery.schedule'], group: 'Clinic' },
  { to: '/ot', label: 'Operation theatre', anyOf: ['eye.surgery.prepare', 'eye.surgery.operate'], group: 'Clinic' },
  { to: '/reminders', label: 'Reminders', permission: 'messages.send', group: 'Clinic' },
  { to: '/insurance', label: 'Insurance claims', permission: 'insurance.read', group: 'Clinic' },
  { to: '/accounts', label: 'Accounts', anyOf: ['billing.report.read', 'billing.dayclose.submit', 'billing.dayclose.approve', 'billing.tariff.manage'], group: 'Clinic' },
  { to: '/reports', label: 'Branch reports', permission: 'billing.report.read', group: 'Clinic' },
  { to: '/laboratory', label: 'Laboratory', anyOf: ['lab.read', 'lab.collect', 'lab.process', 'lab.validate'], group: 'Diagnostics' },
  { to: '/imaging', label: 'Imaging', anyOf: ['radiology.read', 'radiology.perform', 'radiology.report', 'radiology.verify'], group: 'Diagnostics' },
  { to: '/pharmacy', label: 'Pharmacy', anyOf: ['pharmacy.read', 'pharmacy.dispense'], group: 'Pharmacy and optical' },
  { to: '/optical', label: 'Optical shop', anyOf: ['optical.read', 'optical.order'], group: 'Pharmacy and optical' },
  { to: '/optical-lab', label: 'Optical lab', anyOf: ['opticallab.read', 'opticallab.process', 'opticallab.qc'], group: 'Pharmacy and optical' },
  { to: '/inventory', label: 'Inventory and stores', anyOf: ['inventory.read', 'inventory.item.manage'], group: 'Pharmacy and optical' },
  { to: '/patients', label: 'Patient database', permission: 'patient.read', group: 'Clinic' },
  { to: '/staff-access', label: 'Staff and access', permission: 'iam.assignment.read', group: 'Organisation' },
  { to: '/import', label: 'Data from Excel', anyOf: ['billing.tariff.manage', 'patient.import', 'iam.user.manage'], group: 'Organisation' },
  { to: '/centres', label: 'Centres', permission: 'org.centre.read', group: 'Organisation' },
  { to: '/licence', label: 'Licence', permission: 'org.structure.read', group: 'Organisation', advanced: true },
  { to: '/organisation', label: 'Hierarchy and legal entities', permission: 'org.structure.read', group: 'Organisation', advanced: true },
  { to: '/departments', label: 'Department library', permission: 'org.structure.read', group: 'Organisation', advanced: true },
  { to: '/positions', label: 'Position library', permission: 'workforce.read', group: 'People', advanced: true },
  { to: '/people', label: 'People and postings', permission: 'workforce.read', group: 'People', advanced: true },
  { to: '/users', label: 'Users and access', permission: 'iam.assignment.read', group: 'Access', advanced: true },
  { to: '/roles', label: 'Roles', permission: 'iam.role.read', group: 'Access', advanced: true },
  { to: '/approvals', label: 'Approvals', anyOf: ['iam.assignment.approve', 'iam.role.approve'], group: 'Access', advanced: true },
  { to: '/audit', label: 'Audit trail', permission: 'audit.read', group: 'Organisation' },
  { to: '/help/developer/overview', label: 'Developer guide', permission: 'iam.role.approve', group: 'Help', advanced: true },
  { to: '/opening', label: 'Opening and problems', permission: 'org.centre.read', group: 'Help' },
  { to: '/training', label: 'Training', group: 'Help' },
  { to: '/help', label: 'Help centre', group: 'Help' },
  { to: '/help/access', label: 'Access guide', group: 'Help', advanced: true },
];

export function visibleItems(hasAnywhere: (p: string) => boolean): NavItem[] {
  return NAV_ITEMS.filter((i) => (i.permission ? hasAnywhere(i.permission) : i.anyOf ? i.anyOf.some(hasAnywhere) : true));
}
