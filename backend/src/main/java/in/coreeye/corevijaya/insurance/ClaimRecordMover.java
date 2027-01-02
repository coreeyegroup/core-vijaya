package in.coreeye.corevijaya.insurance;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class ClaimRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    ClaimRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        return Map.of("insurance.claim", PatientRecordMover.moveRows(jdbc, "insurance.claim", from, to));
    }
}
