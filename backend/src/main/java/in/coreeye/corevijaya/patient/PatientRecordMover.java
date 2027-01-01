package in.coreeye.corevijaya.patient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Implemented by every module that keeps records of a patient. When two registrations turn out to be the same person,
 * the module moves its rows to the one that stays, inside the caller's transaction, and says which rows moved.
 */
public interface PatientRecordMover {

    /** Table name and the ids moved. Throws a domain exception when its rules do not allow the move. */
    Map<String, List<UUID>> move(UUID from, UUID to);

    /** {@code table} is a constant of the calling module, never input. */
    static List<UUID> moveRows(JdbcClient jdbc, String table, UUID from, UUID to) {
        return jdbc.sql("update " + table + " set patient_id = :to where patient_id = :from returning id")
                .param("to", to).param("from", from).query(UUID.class).list();
    }
}
