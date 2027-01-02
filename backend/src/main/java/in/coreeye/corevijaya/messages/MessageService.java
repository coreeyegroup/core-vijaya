package in.coreeye.corevijaya.messages;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.messages.MessageModels.Reminder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reminders for appointments and follow-ups. The text never names an illness, a doctor's speciality or a medicine. */
@Service
public class MessageService {

    private static final Map<String, String> BUILT_IN = new LinkedHashMap<>();

    static {
        BUILT_IN.put("APPOINTMENT", "Dear {name}, this is a reminder of your appointment at {branch} on {date} at {time}. To change it, please call {phone}.");
        BUILT_IN.put("FOLLOW_UP", "Dear {name}, your next visit at {branch} is due around {date}. Please call {phone} to book a time.");
    }

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;

    MessageService(JdbcClient jdbc, AccessControl access, AuditLog audit) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
    }

    private record Row(String kind, UUID source, UUID patient, String uhid, String name, String mobile, LocalDate date, LocalTime time, Boolean agreed,
                       String channel, OffsetDateTime sentAt) {
    }

    /** Appointments of the day, and follow-ups due within a week of it that nobody has booked. */
    @Transactional(readOnly = true)
    public List<Reminder> reminders(Actor actor, UUID centreId, LocalDate day) {
        access.require(actor, Permission.MESSAGES_SEND, Scope.centre(centreId), "messages.reminder.list", "centre", centreId.toString());
        Map<String, String> texts = new LinkedHashMap<>();
        templates(actor, centreId).forEach(t -> texts.put(t.kind(), t.body()));
        var centre = jdbc.sql("select name, coalesce(mobile, phone, '') as phone from org.centre where id = :c").param("c", centreId)
                .query((rs, i) -> Map.entry(rs.getString("name"), rs.getString("phone"))).single();
        return jdbc.sql("""
                select x.*, p.uhid, trim(p.given_name || ' ' || p.family_name) as name, p.mobile,
                       (select c.granted from patient.consent c where c.patient_id = x.patient_id and c.kind = 'MESSAGES' order by c.recorded_at desc, c.id desc limit 1) as agreed,
                       s.channel, s.sent_at
                from (select 'APPOINTMENT' as kind, a.id as source, a.patient_id, a.appointment_date as day, a.slot_time as at
                      from eyecare.appointment a where a.centre_id = :c and a.status = 'BOOKED' and a.appointment_date = :d
                      union all
                      select 'FOLLOW_UP', v.id, v.patient_id, v.visit_date + cn.follow_up_days, null
                      from eyecare.visit v join eyecare.consultation cn on cn.visit_id = v.id
                      where v.centre_id = :c and v.stage in ('CHECKOUT', 'COMPLETED') and cn.follow_up_days > 0
                        and v.visit_date + cn.follow_up_days between cast(:d as date) - 7 and cast(:d as date) + 7
                        and not exists (select 1 from eyecare.follow_up_closure f where f.visit_id = v.id)
                        and not exists (select 1 from eyecare.appointment a where a.patient_id = v.patient_id and a.status = 'BOOKED' and a.appointment_date >= current_date)
                        and not exists (select 1 from eyecare.visit later where later.patient_id = v.patient_id and later.stage <> 'CANCELLED' and later.checked_in_at > v.checked_in_at)) x
                join patient.patient p on p.id = x.patient_id
                left join lateral (select m.channel, m.sent_at from messages.sent m where m.source_ref = x.source order by m.sent_at desc limit 1) s on true
                order by x.kind, x.day, x.at, name
                """).param("c", centreId).param("d", day)
                .query((rs, i) -> new Row(rs.getString("kind"), rs.getObject("source", UUID.class), rs.getObject("patient_id", UUID.class), rs.getString("uhid"),
                        rs.getString("name"), rs.getString("mobile"), rs.getObject("day", LocalDate.class), rs.getObject("at", LocalTime.class),
                        (Boolean) rs.getObject("agreed"), rs.getString("channel"), rs.getObject("sent_at", OffsetDateTime.class))).list().stream()
                .map(r -> new Reminder(r.kind(), r.source(), r.patient(), r.uhid(), r.name(), r.mobile(), r.date(), r.time(),
                        r.agreed() == null ? "NOT_ASKED" : r.agreed() ? "YES" : "NO",
                        fill(texts.get(r.kind()), r, centre.getKey(), centre.getValue()), r.channel(), r.sentAt())).toList();
    }

    private static String fill(String text, Row r, String branch, String phone) {
        return text.replace("{name}", r.name()).replace("{branch}", branch).replace("{phone}", phone)
                .replace("{date}", r.date().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)))
                .replace("{time}", r.time() == null ? "" : r.time().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)));
    }

    /** Somebody sent it, or is about to: the browser opens WhatsApp or the SMS program with the text. */
    @Transactional
    public void sent(Actor actor, UUID centreId, MessageModels.MarkSent cmd) {
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.MESSAGES_SEND, scope, "messages.reminder.send", "centre", centreId.toString());
        UUID patient = jdbc.sql(cmd.kind().equals("APPOINTMENT") ? "select patient_id from eyecare.appointment where id = :s and centre_id = :c"
                : "select patient_id from eyecare.visit where id = :s and centre_id = :c").param("s", cmd.sourceRef()).param("c", centreId)
                .query(UUID.class).optional().orElseThrow(() -> new NotFoundException("Reminder not found"));
        boolean agreed = jdbc.sql("select granted from patient.consent where patient_id = :p and kind = 'MESSAGES' order by recorded_at desc, id desc limit 1")
                .param("p", patient).query(Boolean.class).optional().orElse(false);
        if (!agreed && !cmd.channel().equals("CALL")) {
            throw new RuleViolationException("messages.consent", "The patient has not agreed to messages. Ask, and write the answer in the patient record");
        }
        UUID id = jdbc.sql("""
                insert into messages.sent (tenant_id, centre_id, patient_id, kind, source_ref, channel, sent_by) values (:t, :c, :p, :k, :s, :ch, :by) returning id""")
                .param("t", actor.tenantId()).param("c", centreId).param("p", patient).param("k", cmd.kind()).param("s", cmd.sourceRef()).param("ch", cmd.channel())
                .param("by", actor.userId()).query(UUID.class).single();
        audit.record(AuditEntry.success(actor, "messages.reminder.send", "message", id, scope, Map.of("kind", cmd.kind(), "channel", cmd.channel())));
    }

    @Transactional(readOnly = true)
    public List<MessageModels.MessageTemplate> templates(Actor actor, UUID centreId) {
        access.require(actor, Permission.MESSAGES_SEND, Scope.centre(centreId), "messages.template.list", "centre", centreId.toString());
        Map<String, String> texts = new LinkedHashMap<>(BUILT_IN);
        jdbc.sql("select kind, body from messages.template where centre_id = :c").param("c", centreId).query(MessageModels.MessageTemplate.class).list()
                .forEach(t -> texts.put(t.kind(), t.body()));
        List<MessageModels.MessageTemplate> result = new ArrayList<>();
        texts.forEach((k, v) -> result.add(new MessageModels.MessageTemplate(k, v)));
        return result;
    }

    @Transactional
    public List<MessageModels.MessageTemplate> saveTemplate(Actor actor, UUID centreId, MessageModels.MessageTemplate cmd) {
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.ORG_CENTRE_CONFIGURE, scope, "messages.template.save", "centre", centreId.toString());
        jdbc.sql("insert into messages.template (tenant_id, centre_id, kind, body) values (:t, :c, :k, :b) on conflict (centre_id, kind) do update set body = excluded.body")
                .param("t", actor.tenantId()).param("c", centreId).param("k", cmd.kind()).param("b", cmd.body().trim()).update();
        audit.record(AuditEntry.success(actor, "messages.template.save", "centre", centreId, scope, Map.of("kind", cmd.kind())));
        return templates(actor, centreId);
    }
}
