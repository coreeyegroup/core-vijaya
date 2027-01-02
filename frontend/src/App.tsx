import { Box, CircularProgress } from '@mui/material';
import { createBrowserRouter, RouterProvider } from 'react-router';

import { SessionProvider, useMeQuery } from './auth/session';
import { ProblemAlert } from './components/ProblemAlert';
import { AppShell } from './layout/AppShell';
import { Approvals } from './pages/Approvals';
import { Audit } from './pages/Audit';
import { CentreWorkspace } from './pages/CentreWorkspace';
import { Centres } from './pages/Centres';
import { Departments } from './pages/Departments';
import { NotFound } from './pages/NotFound';
import { Organisation } from './pages/Organisation';
import { Overview } from './pages/Overview';
import { People } from './pages/People';
import { PersonDetail } from './pages/PersonDetail';
import { MyProfile } from './pages/profile';
import { Positions } from './pages/Positions';
import { RoleDetail } from './pages/RoleDetail';
import { Roles } from './pages/Roles';
import { SignedOut, SignIn } from './pages/SignIn';
import { UserDetail } from './pages/UserDetail';
import { StaffAccess } from './pages/StaffAccess';
import { Users } from './pages/Users';
import { AccessGuide } from './pages/AccessGuide';
import { HelpChapter, HelpHome } from './pages/Help';
import { AccountsDesk } from './pages/clinic/AccountsDesk';
import { BillPage } from './pages/clinic/BillPage';
import { CentreActivity } from './pages/clinic/CentreActivity';
import { Licence } from './pages/Licence';
import { Imaging, Laboratory } from './pages/diagnostics/Diagnostics';
import { Inventory } from './pages/supply/Inventory';
import { OpticalLab, OpticalShop } from './pages/supply/Optical';
import { Pharmacy } from './pages/supply/Pharmacy';
import { ConsultationDesk, OptometryDesk } from './pages/clinic/ClinicalDesks';
import { PatientRecord, Patients } from './pages/clinic/Patients';
import { BillPaper, CreditNotePaper } from './pages/clinic/BillPaper';
import { BranchReports } from './pages/clinic/BranchReports';
import { PatientConsentForm, SurgeryConsentForm } from './pages/clinic/Consent';
import { Insurance } from './pages/clinic/Insurance';
import { PaperForms } from './pages/clinic/PaperForms';
import { PrintPage } from './pages/clinic/PrintPage';
import { ReceptionDesk } from './pages/clinic/ReceptionDesk';
import { Reminders } from './pages/clinic/Reminders';
import { CounsellingDesk, OtDesk, SurgeryPage } from './pages/clinic/Surgery';
import { VisitChartPage } from './pages/clinic/VisitChart';
import { ImportData } from './pages/setup/ImportData';
import { Opening } from './pages/setup/Opening';
import { Training } from './pages/setup/Training';

const router = createBrowserRouter(
  [
    {
      path: '/',
      element: <AppShell />,
      children: [
        { index: true, element: <Overview /> },
        { path: 'activity', element: <CentreActivity /> },
        { path: 'licence', element: <Licence /> },
        { path: 'laboratory', element: <Laboratory /> },
        { path: 'imaging', element: <Imaging /> },
        { path: 'pharmacy', element: <Pharmacy /> },
        { path: 'optical', element: <OpticalShop /> },
        { path: 'optical-lab', element: <OpticalLab /> },
        { path: 'inventory', element: <Inventory /> },
        { path: 'reception', element: <ReceptionDesk /> },
        { path: 'optometry', element: <OptometryDesk /> },
        { path: 'consultation', element: <ConsultationDesk /> },
        { path: 'counselling', element: <CounsellingDesk /> },
        { path: 'ot', element: <OtDesk /> },
        { path: 'insurance', element: <Insurance /> },
        { path: 'reminders', element: <Reminders /> },
        { path: 'accounts', element: <AccountsDesk /> },
        { path: 'patients', element: <Patients /> },
        { path: 'patients/:patientId', element: <PatientRecord /> },
        { path: 'visits/:visitId', element: <VisitChartPage /> },
        { path: 'visits/:visitId/print/:kind', element: <PrintPage /> },
        { path: 'bills/:billId/print', element: <BillPaper /> },
        { path: 'credit-notes/:creditNoteId/print', element: <CreditNotePaper /> },
        { path: 'import', element: <ImportData /> },
        { path: 'opening', element: <Opening /> },
        { path: 'training', element: <Training /> },
        { path: 'reports', element: <BranchReports /> },
        { path: 'paper-forms', element: <PaperForms /> },
        { path: 'patients/:patientId/print/consent', element: <PatientConsentForm /> },
        { path: 'surgeries/:surgeryId/print/consent', element: <SurgeryConsentForm /> },
        { path: 'bills/:billId', element: <BillPage /> },
        { path: 'surgeries/:surgeryId', element: <SurgeryPage /> },
        { path: 'help', element: <HelpHome /> },
        { path: 'help/access', element: <AccessGuide /> },
        { path: 'help/:book/:slug', element: <HelpChapter /> },
        { path: 'centres', element: <Centres /> },
        { path: 'centres/:centreId', element: <CentreWorkspace /> },
        { path: 'organisation', element: <Organisation /> },
        { path: 'departments', element: <Departments /> },
        { path: 'positions', element: <Positions /> },
        { path: 'profile', element: <MyProfile /> },
        { path: 'people', element: <People /> },
        { path: 'people/:personId', element: <PersonDetail /> },
        { path: 'staff-access', element: <StaffAccess /> },
        { path: 'users', element: <Users /> },
        { path: 'users/:userId', element: <UserDetail /> },
        { path: 'roles', element: <Roles /> },
        { path: 'roles/:roleId', element: <RoleDetail /> },
        { path: 'approvals', element: <Approvals /> },
        { path: 'audit', element: <Audit /> },
        { path: '*', element: <NotFound /> },
      ],
    },
  ],
  { basename: __APP_BASE__ },
);

export function App() {
  const isSignedOutPage = window.location.pathname.replace(/\/$/, '').endsWith('/signed-out');
  const me = useMeQuery();
  if (isSignedOutPage) {
    return <SignedOut />;
  }
  if (me.isLoading) {
    return (
      <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }} role="status" aria-label="Loading">
        <CircularProgress />
      </Box>
    );
  }
  if (me.error) {
    if (me.error.status === 401) {
      return <SignIn reason={me.error.code === 'session.ended' ? 'Your session ended or your account has no access. Sign in again.' : undefined} />;
    }
    return <Box sx={{ p: 3 }}><ProblemAlert error={me.error} /></Box>;
  }
  return (
    <SessionProvider me={me.data!}>
      <RouterProvider router={router} />
    </SessionProvider>
  );
}
