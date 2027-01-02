package in.coreeye.corevijaya.operations;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.org.OrgDirectory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Deletes every test patient with visits, surgeries, bills and day closes (ADR-0023). It works in a session with test
 * patients, where row-level security hides the real ones, so the statements below cannot reach a real record.
 */
@Component
class TestDataCleaner {

    /** Children before the rows they point to. */
    private static final List<String> STATEMENTS = List.of(
            "delete from diagnostics.lab_result", "delete from diagnostics.diagnostic_order",
            "delete from pharmacy.prescription_line", "delete from pharmacy.prescription",
            "delete from billing.credit_note", "delete from billing.payment", "delete from billing.bill_line", "delete from billing.bill",
            "delete from billing.day_close", "delete from billing.counter",
            "delete from eyecare.record_correction", "delete from eyecare.follow_up_closure", "delete from eyecare.surgery_case",
            "delete from eyecare.consultation", "delete from eyecare.optometry_record",
            "update eyecare.appointment set visit_id = null where visit_id is not null", "delete from eyecare.visit", "delete from eyecare.appointment",
            "delete from eyecare.daily_counter",
            "delete from insurance.claim_event", "delete from insurance.claim", "delete from messages.sent", "delete from patient.allergy",
            "delete from patient.consent", "delete from patient.merge", "delete from patient.patient", "delete from patient.uhid_counter");

    private final JdbcClient jdbc;
    private final OrgDirectory directory;
    private final AuditLog audit;
    private final TransactionTemplate tx;

    TestDataCleaner(JdbcClient jdbc, OrgDirectory directory, AuditLog audit, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.directory = directory;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactions);
    }

    /** Returns how many test patients there were. Test logins stay. */
    int clear(String tenantCode) {
        UUID tenant = directory.tenantIdByCode(tenantCode).orElseThrow(() -> new IllegalStateException("The organisation does not exist yet"));
        return TenantContext.callWithTestPatients(tenant, () -> tx.execute(status -> {
            if (!jdbc.sql("select org.practising()").query(Boolean.class).single()) {
                throw new IllegalStateException("This organisation holds only sample data; there is nothing to separate");
            }
            int patients = jdbc.sql("select count(*) from patient.patient").query(Integer.class).single();
            STATEMENTS.forEach(s -> jdbc.sql(s).update());
            audit.record(AuditEntry.system(tenant, "system", "patient.test-data.clear", "tenant", tenant, Scope.tenant(tenant), Map.of("patients", patients)));
            return patients;
        }));
    }
}
