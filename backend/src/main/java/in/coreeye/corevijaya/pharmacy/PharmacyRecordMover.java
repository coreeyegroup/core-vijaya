package in.coreeye.corevijaya.pharmacy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class PharmacyRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    PharmacyRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        Map<String, List<UUID>> moved = new LinkedHashMap<>();
        moved.put("pharmacy.prescription", PatientRecordMover.moveRows(jdbc, "pharmacy.prescription", from, to));
        moved.put("pharmacy.sale", PatientRecordMover.moveRows(jdbc, "pharmacy.sale", from, to));
        return moved;
    }
}
