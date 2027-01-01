package in.coreeye.corevijaya.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.iam.AssignmentService;
import in.coreeye.corevijaya.iam.IamModels;
import in.coreeye.corevijaya.iam.IdentityProvisioner;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.DomainException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.org.OrgModels;
import in.coreeye.corevijaya.org.OrgService;
import in.coreeye.corevijaya.support.PostgresTestBase;
import in.coreeye.corevijaya.workforce.WorkforceModels;
import in.coreeye.corevijaya.workforce.WorkforceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.context.request.RequestContextHolder;

/** The Vijaya organisation: two branches, each login limited to its job and branches, safe to run twice. */
@SpringBootTest(properties = "CORE_VIJAYA_ENVIRONMENT=demo")
class VijayaSetupTest extends PostgresTestBase {

    @Autowired VijayaSetup setup;
    @Autowired OrgDirectory directory;
    @Autowired AccessControl access;
    @Autowired AssignmentService assignments;
    @Autowired JdbcClient jdbc;
    @Autowired WorkforceService workforce;
    @Autowired OrgService org;
    @MockitoBean IdentityProvisioner provisioner;

    private String code;

    @Test
    void createsTwoBranchesWithSeparateAccess() {
        when(provisioner.create(any(), any(), any(), any(), anyBoolean()))
                .thenAnswer(inv -> new IdentityProvisioner.ProvisionedIdentity("kc-" + UUID.randomUUID(), "Temporary1234Ab"));
        code = "vijaya-" + UUID.randomUUID().toString().substring(0, 6);
        List<CredentialsFile.Entry> logins = new ArrayList<>();
        VijayaSetup.Summary s = setup.load(code, logins);
        assertThat(s.branches()).isEqualTo(2);
        // owner, standby, developer and the sample staff
        assertThat(logins).hasSize(3 + VijayaSetup.SAMPLES.size());
        assertThat(logins).extracting(CredentialsFile.Entry::username).doesNotHaveDuplicates();

        UUID tenant = directory.tenantIdByCode(code).orElseThrow();
        TenantContext.callAs(tenant, () -> {
            UUID vjn = centre("VJN");
            UUID ndh = centre("NDH");
            Scope all = Scope.tenant(tenant);

            // Developer: every licensed permission everywhere; modules outside the licence stay off.
            Actor developer = actor("developer");
            assertThat(access.holds(developer, Permission.EYE_CONSULTATION_RECORD, all)).isTrue();
            assertThat(access.holds(developer, Permission.IAM_ROLE_DRAFT, all)).isTrue();
            assertThat(access.holds(developer, Permission.PHARMACY_DISPENSE, all)).isFalse();

            // Owner and administrator: both branches, money and staff, no clinical notes.
            for (String key : List.of("owner", "admin")) {
                for (UUID c : List.of(vjn, ndh)) {
                    assertThat(can(key, Permission.BILLING_DISCOUNT_APPROVE, c)).as(key).isTrue();
                    assertThat(can(key, Permission.PATIENT_READ, c)).as(key).isTrue();
                    assertThat(can(key, Permission.EYE_CLINICAL_READ, c)).as(key).isFalse();
                }
            }
            assertThat(access.holds(actor("admin"), Permission.IAM_USER_MANAGE, all)).as("cannot touch the developer").isFalse();

            // Single-branch staff hold their job at their branch only.
            assertOnly("reception.vjn", Permission.PATIENT_REGISTER, vjn, ndh);
            assertOnly("optometrist.ndh", Permission.EYE_OPTOMETRY_RECORD, ndh, vjn);
            assertOnly("doctor.vjn", Permission.EYE_CONSULTATION_RECORD, vjn, ndh);
            assertOnly("counsellor.ndh", Permission.EYE_COUNSELLING_RECORD, ndh, vjn);
            assertOnly("accounts.vjn", Permission.BILLING_DAYCLOSE_SUBMIT, vjn, ndh);
            assertOnly("manager.ndh", Permission.BILLING_DISCOUNT_APPROVE, ndh, vjn);
            assertOnly("otnurse.vjn", Permission.EYE_SURGERY_PREPARE, vjn, ndh);
            assertThat(can("reception.vjn", Permission.EYE_CLINICAL_READ, vjn)).isFalse();
            assertThat(can("reception.vjn", Permission.BILLING_DISCOUNT_APPROVE, vjn)).isFalse();
            assertThat(can("accounts.vjn", Permission.PATIENT_READ, vjn)).isFalse();
            assertThat(can("accounts.vjn", Permission.BILLING_DAYCLOSE_APPROVE, vjn)).isFalse();
            assertThat(can("manager.vjn", Permission.EYE_CLINICAL_READ, vjn)).isFalse();
            assertThat(can("manager.vjn", Permission.IAM_USER_MANAGE, vjn)).isFalse();

            // One login, two branches: the same job at both, or a different job at each.
            assertThat(can("doctor.both", Permission.EYE_CONSULTATION_RECORD, vjn)).isTrue();
            assertThat(can("doctor.both", Permission.EYE_CONSULTATION_RECORD, ndh)).isTrue();
            assertOnly("mixed", Permission.PATIENT_REGISTER, vjn, ndh);
            assertOnly("mixed", Permission.BILLING_DAYCLOSE_SUBMIT, ndh, vjn);

            // Access levels: a manager gives lower roles at the own branch only, and somebody else approves.
            Actor manager = actor("manager.vjn");
            UUID target = actor("optometrist.vjn").userId();
            IamModels.AssignmentView asked = assignments.request(manager, ask(target, "VIJAYA_RECEPTION", vjn));
            assertThatThrownBy(() -> assignments.approve(manager, asked.id(), new IamModels.Decision("me", asked.version())))
                    .isInstanceOf(DomainException.class);
            assignments.approve(actor("admin"), asked.id(), new IamModels.Decision("Cover", asked.version()));
            newRequest();
            assertOnly("optometrist.vjn", Permission.PATIENT_REGISTER, vjn, ndh);
            assertThatThrownBy(() -> assignments.request(manager, ask(target, "VIJAYA_RECEPTION", ndh))).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> assignments.request(manager, ask(target, "VIJAYA_DOCTOR", vjn))).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> assignments.request(actor("admin"), ask(target, "VIJAYA_ADMIN", vjn))).isInstanceOf(DomainException.class);

            // Each branch has its own price list; surgery is available at both.
            assertOnly("otnurse.ndh", Permission.EYE_SURGERY_PREPARE, ndh, vjn);
            assertThat(count("select count(*) from billing.tariff_item where centre_id = '" + vjn + "' and category = 'SURGERY_PACKAGE'")).isPositive();
            assertThat(count("select count(*) from billing.tariff_item where centre_id = '" + ndh + "' and category = 'SURGERY_PACKAGE'")).isPositive();

            // Medical notes for the administrator: an option only the developer or owner can give.
            UUID admin = actor("admin").userId();
            assertThatThrownBy(() -> assignments.request(actor("admin"), ask(target, VijayaSetup.CLINICAL_VIEW, vjn))).isInstanceOf(DomainException.class);
            IamModels.AssignmentView notes = assignments.request(developer, ask(admin, VijayaSetup.CLINICAL_VIEW, vjn));
            assignments.approve(actor("owner"), notes.id(), new IamModels.Decision("Administrator is a doctor", notes.version()));
            newRequest();
            assertOnly("admin", Permission.EYE_CLINICAL_READ, vjn, ndh);
            assertThat(can("admin", Permission.EYE_CONSULTATION_RECORD, vjn)).as("view only").isFalse();

            // Switch a branch off.
            UUID off = jdbc.sql("select id from iam.role_assignment where user_id = :u and scope_id = :c and status = 'ACTIVE'")
                    .param("u", actor("doctor.both").userId()).param("c", ndh).query(UUID.class).single();
            int version = jdbc.sql("select version from iam.role_assignment where id = :i").param("i", off).query(Integer.class).single();
            assignments.revoke(actor("admin"), off, new IamModels.Revoke("No longer works at this branch", version));
            newRequest();
            assertOnly("doctor.both", Permission.EYE_CONSULTATION_RECORD, vjn, ndh);
            return null;
        });

        // A second run adds nothing and does not switch the revoked branch back on.
        long grants = TenantContext.callAs(tenant, () -> count("select count(*) from iam.role_assignment"));
        List<CredentialsFile.Entry> again = new ArrayList<>();
        setup.load(code, again);
        newRequest();
        assertThat(again).isEmpty();
        TenantContext.callAs(tenant, () -> {
            assertThat(count("select count(*) from iam.role_assignment")).isEqualTo(grants);
            assertThat(count("select count(*) from org.centre")).isEqualTo(2);
            assertOnly("doctor.both", Permission.EYE_CONSULTATION_RECORD, centre("VJN"), centre("NDH"));
            return null;
        });
    }

    @Test
    void staffProfilesAndBranchDetailsAreEditableByTheRightPeople() {
        when(provisioner.create(any(), any(), any(), any(), anyBoolean()))
                .thenAnswer(inv -> new IdentityProvisioner.ProvisionedIdentity("kc-" + UUID.randomUUID(), "Temporary1234Ab"));
        code = "vijaya-" + UUID.randomUUID().toString().substring(0, 6);
        setup.load(code, new ArrayList<>());
        UUID tenant = directory.tenantIdByCode(code).orElseThrow();
        TenantContext.callAs(tenant, () -> {
            Actor admin = actor("admin");
            Actor doctor = actor("doctor.vjn");
            Actor reception = actor("reception.vjn");

            // Everybody sees and updates their own contact details, nothing else.
            WorkforceModels.PersonProfile mine = workforce.myProfile(reception);
            assertThat(mine.editable()).isFalse();
            assertThat(mine.employeeNo()).startsWith("E");
            mine = workforce.updateMyProfile(reception, new WorkforceModels.UpdateMyProfile("98450 00001", " ", "12 Sample Street", "Sample Contact", "98450 00002", mine.version()));
            assertThat(mine.mobile()).isEqualTo("98450 00001");
            assertThat(mine.alternatePhone()).isNull();
            assertThatThrownBy(() -> workforce.profile(reception, doctor.personId())).isInstanceOf(DomainException.class);

            // The branch manager sees the work details of staff, not their home address.
            WorkforceModels.PersonProfile seen = workforce.profile(actor("manager.vjn"), reception.personId());
            assertThat(seen.mobile()).isEqualTo("98450 00001");
            assertThat(seen.privateVisible()).isFalse();
            assertThat(seen.address()).isNull();
            assertThatThrownBy(() -> workforce.updateProfile(actor("manager.vjn"), reception.personId(), change(workforce.myProfile(reception), "X", "x@sample.invalid")))
                    .isInstanceOf(DomainException.class);

            // The administrator completes a doctor's record; the login account gets the new name and email.
            WorkforceModels.PersonProfile before = workforce.profile(admin, doctor.personId());
            WorkforceModels.PersonProfile after = workforce.updateProfile(admin, doctor.personId(), change(before, "Kavya", "kavya@" + code + ".invalid"));
            assertThat(after.givenName()).isEqualTo("Kavya");
            assertThat(after.registrationNo()).isEqualTo("KMC 00000");
            verify(provisioner).updateDetails(any(), eq("kavya@" + code + ".invalid"), eq("Kavya"), eq(before.familyName()));
            assertThatThrownBy(() -> workforce.updateProfile(admin, doctor.personId(), change(before, "Old", "old@sample.invalid")))
                    .as("somebody else changed it meanwhile").isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> workforce.updateProfile(admin, actor("developer").personId(), change(before, "X", "y@sample.invalid")))
                    .as("the developer's record").isInstanceOf(DomainException.class);

            // A person the administrator adds can be completed before the first posting.
            UUID added = workforce.createPerson(admin, new WorkforceModels.CreatePerson("New", "Joiner", "new@" + code + ".invalid"), true).id();
            assertThat(workforce.profile(admin, added).editable()).isTrue();
            assertThat(workforce.people(admin)).extracting(WorkforceModels.PersonView::id).contains(added);

            // Branch details: Vijayanagar starts as the main branch; the mark moves, never doubles.
            UUID vjn = centre("VJN");
            UUID ndh = centre("NDH");
            OrgModels.CentreProfile main = org.centreProfile(reception, vjn);
            assertThat(main.main()).isTrue();
            assertThat(main.pincode()).isEqualTo("560040");
            OrgModels.CentreProfile second = org.centreProfile(admin, ndh);
            assertThat(second.main()).isFalse();
            assertThatThrownBy(() -> org.updateCentre(reception, vjn, details(main, "x", true))).isInstanceOf(DomainException.class);
            second = org.updateCentre(admin, ndh, details(second, "Sample Road", true));
            assertThat(second.addressLine1()).isEqualTo("Sample Road");
            assertThat(org.centreProfile(admin, vjn).main()).isFalse();
            return null;
        });
        // Running the setup again keeps what was edited.
        setup.load(code, new ArrayList<>());
        newRequest();
        TenantContext.callAs(tenant, () -> {
            assertThat(org.centreProfile(actor("admin"), centre("NDH")).addressLine1()).isEqualTo("Sample Road");
            assertThat(org.centreProfile(actor("admin"), centre("NDH")).main()).isTrue();
            return null;
        });
    }

    private static WorkforceModels.UpdatePerson change(WorkforceModels.PersonProfile p, String given, String email) {
        return new WorkforceModels.UpdatePerson("Dr.", given, p.familyName(), email, "98450 00003", "MBBS, MS", "Cataract", "KMC 00000",
                "Karnataka Medical Council", null, null, null, null, null, null, p.version());
    }

    private static OrgModels.UpdateCentre details(OrgModels.CentreProfile p, String address, boolean main) {
        return new OrgModels.UpdateCentre(p.name(), main, address, null, null, "Bengaluru", "Karnataka", "560056", null, null, null, null, null, null, p.version());
    }

    private IamModels.RequestAssignment ask(UUID user, String role, UUID centre) {
        UUID roleId = jdbc.sql("select id from iam.role where code = :c").param("c", role).query(UUID.class).single();
        return new IamModels.RequestAssignment("ACCESS", user, roleId, "CENTRE", centre, null, null, null, "Cover");
    }

    private boolean can(String key, Permission permission, UUID centre) {
        return access.holds(actor(key), permission, Scope.centre(centre));
    }

    private void assertOnly(String key, Permission permission, UUID here, UUID notThere) {
        assertThat(can(key, permission, here)).as(key + " " + permission + " at own branch").isTrue();
        assertThat(can(key, permission, notThere)).as(key + " " + permission + " at other branch").isFalse();
    }

    private UUID centre(String centreCode) {
        return jdbc.sql("select id from org.centre where code = :c").param("c", centreCode).query(UUID.class).single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    private static void newRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private Actor actor(String key) {
        return jdbc.sql("""
                select u.id, u.tenant_id, u.person_id, u.username, u.access_version from iam.user_account u
                join workforce.person p on p.id = u.person_id where lower(p.email) like :e""").param("e", key + "@" + code + ".%")
                .query((rs, i) -> new Actor(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                        rs.getObject("person_id", UUID.class), rs.getString("username"), rs.getInt("access_version"))).single();
    }
}
