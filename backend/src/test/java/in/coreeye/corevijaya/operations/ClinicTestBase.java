package in.coreeye.corevijaya.operations;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.UUID;

import in.coreeye.corevijaya.iam.IdentityProvisioner;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.support.PostgresTestBase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.context.request.RequestContextHolder;

/** A real clinic organisation (both branches, test staff for every job, sample prices) to try a feature in. */
@SpringBootTest(properties = "CORE_VIJAYA_ENVIRONMENT=demo")
abstract class ClinicTestBase extends PostgresTestBase {

    @Autowired VijayaSetup setup;
    @Autowired OrgDirectory directory;
    @Autowired JdbcClient jdbc;
    @MockitoBean IdentityProvisioner provisioner;
    String code;

    UUID clinic(String prefix) {
        when(provisioner.create(any(), any(), any(), any(), anyBoolean()))
                .thenAnswer(inv -> new IdentityProvisioner.ProvisionedIdentity("kc-" + UUID.randomUUID(), "Temporary1234Ab"));
        code = prefix + "-" + UUID.randomUUID().toString().substring(0, 6);
        setup.load(code, new ArrayList<>());
        newRequest();
        return directory.tenantIdByCode(code).orElseThrow();
    }

    void in(UUID tenant, Runnable work) {
        TenantContext.callAs(tenant, () -> {
            work.run();
            return null;
        });
    }

    static void newRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    UUID centre(String centreCode) {
        return jdbc.sql("select id from org.centre where code = :c").param("c", centreCode).query(UUID.class).single();
    }

    long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    Actor actor(String key) {
        return jdbc.sql("""
                select u.id, u.tenant_id, u.person_id, u.username, u.access_version from iam.user_account u
                join workforce.person p on p.id = u.person_id where lower(p.email) like :e""").param("e", key + "@" + code + ".%")
                .query((rs, i) -> new Actor(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                        rs.getObject("person_id", UUID.class), rs.getString("username"), rs.getInt("access_version"))).single();
    }
}
