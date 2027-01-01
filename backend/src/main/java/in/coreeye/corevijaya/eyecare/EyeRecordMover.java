package in.coreeye.corevijaya.eyecare;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class EyeRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    EyeRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        boolean bothHere = jdbc.sql("""
                select exists(select 1 from eyecare.visit a join eyecare.visit b on b.centre_id = a.centre_id and b.visit_date = a.visit_date
                    where a.patient_id = :from and b.patient_id = :to and a.stage not in ('COMPLETED', 'CANCELLED')
                      and b.stage not in ('COMPLETED', 'CANCELLED'))
                """).param("from", from).param("to", to).query(Boolean.class).single();
        if (bothHere) {
            throw new ConflictException("patient.merge.both-open", "Both records have an open visit on the same day; complete or cancel one of them first");
        }
        Map<String, List<UUID>> moved = new LinkedHashMap<>();
        moved.put("eyecare.appointment", PatientRecordMover.moveRows(jdbc, "eyecare.appointment", from, to));
        moved.put("eyecare.visit", PatientRecordMover.moveRows(jdbc, "eyecare.visit", from, to));
        moved.put("eyecare.surgery_case", PatientRecordMover.moveRows(jdbc, "eyecare.surgery_case", from, to));
        return moved;
    }
}
