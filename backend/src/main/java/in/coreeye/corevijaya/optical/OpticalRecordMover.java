package in.coreeye.corevijaya.optical;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class OpticalRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    OpticalRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        Map<String, List<UUID>> moved = new LinkedHashMap<>();
        moved.put("optical.spectacle_order", PatientRecordMover.moveRows(jdbc, "optical.spectacle_order", from, to));
        return moved;
    }
}
