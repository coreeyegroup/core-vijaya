package in.coreeye.corevijaya.billing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class BillRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    BillRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        Map<String, List<UUID>> moved = new LinkedHashMap<>();
        moved.put("billing.bill", PatientRecordMover.moveRows(jdbc, "billing.bill", from, to));
        return moved;
    }
}
