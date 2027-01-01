package in.coreeye.corevijaya.diagnostics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class DiagnosticRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    DiagnosticRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        Map<String, List<UUID>> moved = new LinkedHashMap<>();
        moved.put("diagnostics.diagnostic_order", PatientRecordMover.moveRows(jdbc, "diagnostics.diagnostic_order", from, to));
        return moved;
    }
}
