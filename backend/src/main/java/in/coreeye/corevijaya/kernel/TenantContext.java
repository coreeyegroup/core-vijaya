package in.coreeye.corevijaya.kernel;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Tenant of the current thread. The data source copies it into the database
 * session setting app.tenant_id, which row-level security enforces (ADR-0007).
 * The same way app.test says that this thread works with test patients (ADR-0023).
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> TEST = new ThreadLocal<>();

    private TenantContext() {
    }

    public static UUID get() {
        return CURRENT.get();
    }

    public static void set(UUID tenantId) {
        if (tenantId == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(tenantId);
        }
    }

    public static void clear() {
        CURRENT.remove();
        TEST.remove();
    }

    /** True: this thread sees and creates only test patients. Otherwise only real ones. */
    public static boolean isTest() {
        return Boolean.TRUE.equals(TEST.get());
    }

    public static void setTest(boolean test) {
        if (test) {
            TEST.set(true);
        } else {
            TEST.remove();
        }
    }

    /** Runs work in the tenant with its test patients. */
    public static <T> T callWithTestPatients(UUID tenantId, Supplier<T> work) {
        boolean previous = isTest();
        setTest(true);
        try {
            return callAs(tenantId, work);
        } finally {
            setTest(previous);
        }
    }

    /** Runs work in the given tenant and restores the previous tenant afterwards. */
    public static <T> T callAs(UUID tenantId, Supplier<T> work) {
        UUID previous = CURRENT.get();
        set(tenantId);
        try {
            return work.get();
        } finally {
            set(previous);
        }
    }
}
