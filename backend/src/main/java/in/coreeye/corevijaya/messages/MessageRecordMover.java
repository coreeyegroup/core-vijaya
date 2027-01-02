package in.coreeye.corevijaya.messages;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.patient.PatientRecordMover;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class MessageRecordMover implements PatientRecordMover {

    private final JdbcClient jdbc;

    MessageRecordMover(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, List<UUID>> move(UUID from, UUID to) {
        return Map.of("messages.sent", PatientRecordMover.moveRows(jdbc, "messages.sent", from, to));
    }
}
