package in.coreeye.corevijaya.patient;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.BusinessTime;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.patient.PatientModels.PatientView;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Patient registration and search. A patient has one UHID for the whole group:
 * registration happens at a centre (patient.register there), and staff holding
 * patient.read at any centre can find the patient wherever they were registered.
 * Opening a patient record is audited.
 */
@Service
public class PatientService implements PatientDirectory {

    private static final String SELECT = """
            select p.id, p.uhid, p.given_name, p.family_name, trim(p.given_name || ' ' || p.family_name) as full_name, p.sex,
                   p.birth_date, p.birth_date_estimated,
                   case when p.birth_date is null then null else extract(year from age(current_date, p.birth_date))::int end as age_years,
                   p.mobile, p.email, p.address_line, p.city, p.state, p.pincode, p.abha_number, p.guardian_name,
                   p.emergency_contact_name, p.emergency_contact_phone, p.registered_centre_id, c.name as registered_centre_name,
                   p.is_demo as demo, p.status, p.merged_into_id,
                   (select k.uhid from patient.patient k where k.id = p.merged_into_id) as merged_into_uhid, p.old_number, p.created_at, p.version
            from patient.patient p join org.centre c on c.id = p.registered_centre_id
            """;

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final OrgDirectory org;
    private final List<PatientRecordMover> movers;

    PatientService(JdbcClient jdbc, AccessControl access, AuditLog audit, OrgDirectory org, List<PatientRecordMover> movers) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.org = org;
        this.movers = movers;
    }

    // ---------------------------------------------------------------- directory

    @Override
    public Optional<PatientRef> patient(UUID patientId) {
        return jdbc.sql("""
                select id, tenant_id, uhid, trim(given_name || ' ' || family_name) as full_name, sex,
                       case when birth_date is null then null else extract(year from age(current_date, birth_date))::int end as age_years,
                       mobile, status
                from patient.patient where id = :id
                """).param("id", patientId).query(PatientRef.class).optional();
    }

    // ---------------------------------------------------------------- commands

    @Transactional
    public PatientView register(Actor actor, PatientModels.RegisterPatient cmd) {
        var centre = org.centre(cmd.centreId()).orElseThrow(() -> new NotFoundException("Centre not found"));
        Scope scope = Scope.centre(centre.id());
        access.require(actor, Permission.PATIENT_REGISTER, scope, "patient.register", "patient", null);
        if (!"ACTIVE".equals(centre.status())) {
            throw new RuleViolationException("org.centre.retired", "The centre is retired");
        }
        LocalDate birthDate = birthDate(cmd.birthDate(), cmd.ageYears());
        if (!cmd.confirmNotDuplicate()) {
            List<String> matches = possibleDuplicates(cmd.givenName(), cmd.familyName(), cmd.mobile(), birthDate, null);
            if (!matches.isEmpty()) {
                throw new ConflictException("patient.possible-duplicate",
                        "This may be an existing patient: " + String.join(", ", matches)
                                + ". Open the existing record, or confirm this is a different person.");
            }
        }
        String next = nextUhid(actor);
        Map<String, Object> p = fields(cmd.givenName(), cmd.familyName(), cmd.sex(), birthDate,
                cmd.birthDate() == null && cmd.ageYears() != null, cmd.mobile(), cmd.email(), cmd.addressLine(), cmd.city(),
                cmd.state(), cmd.pincode(), cmd.abhaNumber(), cmd.guardianName(), cmd.emergencyContactName(),
                cmd.emergencyContactPhone());
        UUID id = insert(actor, centre.id(), next, null, p);
        audit.record(AuditEntry.success(actor, "patient.register", "patient", id, scope, Map.of("uhid", next)));
        return row(id);
    }

    private String nextUhid(Actor actor) {
        return jdbc.sql("""
                insert into patient.uhid_counter (tenant_id, prefix, last_value)
                select :t, case when org.test_mode() then 'TEST' else 'VEC' end, 1
                on conflict (tenant_id, is_demo) do update set last_value = patient.uhid_counter.last_value + 1
                returning prefix, last_value
                """).param("t", actor.tenantId())
                .query((rs, i) -> rs.getString("prefix") + String.format("%06d", rs.getLong("last_value"))).single();
    }

    private UUID insert(Actor actor, UUID centre, String uhid, String oldNumber, Map<String, Object> p) {
        p.put("t", actor.tenantId());
        p.put("uhid", uhid);
        p.put("old", oldNumber);
        p.put("centre", centre);
        p.put("by", actor.userId());
        return jdbc.sql("""
                insert into patient.patient (tenant_id, uhid, old_number, given_name, family_name, sex, birth_date, birth_date_estimated,
                    mobile, email, address_line, city, state, pincode, abha_number, guardian_name, emergency_contact_name,
                    emergency_contact_phone, registered_centre_id, created_by)
                values (:t, :uhid, :old, :given, :family, :sex, :birth, :estimated, :mobile, :email, :address, :city, :state,
                    :pincode, :abha, :guardian, :ecName, :ecPhone, :centre, :by)
                returning id
                """).params(p).query(UUID.class).single();
    }

    // ---------------------------------------------------------------- allergies (ADR-0025)

    private static final List<Permission> CLINICAL = List.of(Permission.EYE_CLINICAL_READ, Permission.PHARMACY_DISPENSE, Permission.EYE_OPTOMETRY_RECORD,
            Permission.EYE_CONSULTATION_RECORD, Permission.EYE_SURGERY_PREPARE);

    /** For everybody who gives or prepares medicine, at any branch: an allergy does not end at the door of one branch. */
    @Transactional(readOnly = true)
    public List<PatientModels.AllergyView> allergies(Actor actor, UUID patientId) {
        if (CLINICAL.stream().allMatch(p -> access.centresWhere(actor, p).isEmpty())) {
            access.requireAnywhere(actor, Permission.EYE_CLINICAL_READ, "patient.allergy.list", "patient");
        }
        row(patientId);
        return jdbc.sql("""
                select a.id, a.kind, a.name, a.reaction,
                       (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = a.noted_by) as noted_by_name,
                       a.noted_at
                from patient.allergy a where a.patient_id = :p and a.ended_at is null order by a.kind, a.noted_at
                """).param("p", patientId).query(PatientModels.AllergyView.class).list();
    }

    @Transactional
    public List<PatientModels.AllergyView> noteAllergy(Actor actor, UUID patientId, PatientModels.NoteAllergy cmd) {
        requireRecords(actor, "patient.allergy.note");
        requireActive(row(patientId));
        boolean none = "NONE_KNOWN".equals(cmd.kind());
        if (!none && (cmd.name() == null || cmd.name().isBlank())) {
            throw new RuleViolationException("patient.allergy.name", "Write the medicine, substance or condition");
        }
        var known = allergies(actor, patientId);
        if (none && known.stream().anyMatch(a -> "ALLERGY".equals(a.kind()))) {
            throw new RuleViolationException("patient.allergy.known", "An allergy is written down. End it first if it was a mistake");
        }
        // "No known allergy" is replaced by a later answer.
        known.stream().filter(a -> "NONE_KNOWN".equals(a.kind()) && (none || "ALLERGY".equals(cmd.kind()))).forEach(a -> end(actor, a.id(), "Asked again"));
        UUID id = jdbc.sql("insert into patient.allergy (tenant_id, patient_id, kind, name, reaction, noted_by) values (:t, :p, :k, :n, :r, :by) returning id")
                .param("t", actor.tenantId()).param("p", patientId).param("k", cmd.kind()).param("n", none ? "No known allergy" : cmd.name().trim())
                .param("r", blank(cmd.reaction())).param("by", actor.userId()).query(UUID.class).single();
        audit.record(AuditEntry.success(actor, "patient.allergy.note", "patient", patientId, null, Map.of("allergy", id.toString(), "kind", cmd.kind())));
        return allergies(actor, patientId);
    }

    @Transactional
    public List<PatientModels.AllergyView> endAllergy(Actor actor, UUID patientId, UUID allergyId, PatientModels.EndAllergy cmd) {
        requireRecords(actor, "patient.allergy.end");
        if (allergies(actor, patientId).stream().noneMatch(a -> a.id().equals(allergyId))) {
            throw new NotFoundException("Allergy not found");
        }
        end(actor, allergyId, cmd.reason());
        audit.record(AuditEntry.success(actor, "patient.allergy.end", "patient", patientId, null, Map.of("allergy", allergyId.toString(), "reason", cmd.reason())));
        return allergies(actor, patientId);
    }

    private void end(Actor actor, UUID allergy, String reason) {
        jdbc.sql("update patient.allergy set ended_at = now(), ended_by = :by, end_reason = :r where id = :id").param("by", actor.userId()).param("r", reason)
                .param("id", allergy).update();
    }

    private void requireRecords(Actor actor, String action) {
        if (access.centresWhere(actor, Permission.EYE_OPTOMETRY_RECORD).isEmpty() && access.centresWhere(actor, Permission.EYE_SURGERY_PREPARE).isEmpty()) {
            access.requireAnywhere(actor, Permission.EYE_CONSULTATION_RECORD, action, "patient");
        }
    }

    // ---------------------------------------------------------------- patients from before this system (ADR-0024)

    /** The record that is already here for this old patient: same old number at the branch, or the same person. */
    @Transactional(readOnly = true)
    public Optional<String> knownAs(Actor actor, UUID centreId, PatientModels.OldPatient old) {
        access.require(actor, Permission.PATIENT_IMPORT, Scope.centre(centreId), "patient.import", "patient", null);
        if (old.oldNumber() != null) {
            Optional<String> same = jdbc.sql("""
                    select uhid || ' ' || trim(given_name || ' ' || family_name) from patient.patient
                    where registered_centre_id = :c and upper(old_number) = upper(:n)
                    """).param("c", centreId).param("n", old.oldNumber()).query(String.class).optional();
            if (same.isPresent()) {
                return same;
            }
        }
        // An estimated birth date proves nothing; then only name and mobile together count.
        return possibleDuplicates(old.givenName(), old.familyName(), old.mobile(), old.birthDateEstimated() ? null : old.birthDate(), null).stream().findFirst();
    }

    /** One line of an old register. The import keeps the record of who brought in which list; there is no audit line per patient. */
    @Transactional
    public PatientView importOld(Actor actor, UUID centreId, PatientModels.OldPatient old) {
        access.require(actor, Permission.PATIENT_IMPORT, Scope.centre(centreId), "patient.import", "patient", null);
        Map<String, Object> p = fields(old.givenName(), old.familyName(), old.sex(), old.birthDate(), old.birthDateEstimated(), old.mobile(), null,
                old.addressLine(), old.city(), null, old.pincode(), null, old.guardianName(), null, null);
        return row(insert(actor, centreId, nextUhid(actor), old.oldNumber(), p));
    }

    /** Takes an imported patient back. A patient who already has a visit, a booking, a bill or a changed record stays. */
    @Transactional
    public void removeImported(Actor actor, UUID patientId) {
        PatientView p = row(patientId);
        access.require(actor, Permission.PATIENT_IMPORT, Scope.centre(p.registeredCentreId()), "patient.import.undo", "patient", patientId.toString());
        if (p.version() != 0) {
            throw new RuleViolationException("patient.import.changed", "the record was changed since, so it stays");
        }
        try {
            jdbc.sql("delete from patient.patient where id = :id").param("id", patientId).update();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new RuleViolationException("patient.import.used", "the patient already has records here, so it stays");
        }
    }

    @Transactional
    public PatientView update(Actor actor, UUID patientId, PatientModels.UpdatePatient cmd) {
        PatientView current = row(patientId);
        requireActive(current);
        Scope scope = Scope.centre(current.registeredCentreId());
        // One identity for the group: registration staff at any centre may correct demographics.
        access.requireAnywhere(actor, Permission.PATIENT_REGISTER, "patient.update", "patient");
        LocalDate birthDate = birthDate(cmd.birthDate(), cmd.ageYears());
        Map<String, Object> p = fields(cmd.givenName(), cmd.familyName(), cmd.sex(), birthDate,
                cmd.birthDate() == null && cmd.ageYears() != null, cmd.mobile(), cmd.email(), cmd.addressLine(), cmd.city(),
                cmd.state(), cmd.pincode(), cmd.abhaNumber(), cmd.guardianName(), cmd.emergencyContactName(),
                cmd.emergencyContactPhone());
        p.put("id", patientId);
        p.put("v", cmd.expectedVersion());
        int n = jdbc.sql("""
                update patient.patient set given_name = :given, family_name = :family, sex = :sex, birth_date = :birth,
                    birth_date_estimated = :estimated, mobile = :mobile, email = :email, address_line = :address, city = :city,
                    state = :state, pincode = :pincode, abha_number = :abha, guardian_name = :guardian,
                    emergency_contact_name = :ecName, emergency_contact_phone = :ecPhone, version = version + 1
                where id = :id and version = :v
                """).params(p).update();
        if (n == 0) {
            throw new ConflictException("patient.changed", "Someone else changed this patient. Reload and try again.");
        }
        Map<String, Object> details = new HashMap<>();
        details.put("uhid", current.uhid());
        details.put("before", Map.of("name", current.fullName(), "mobile", String.valueOf(current.mobile())));
        audit.record(AuditEntry.success(actor, "patient.update", "patient", patientId, scope, details));
        return row(patientId);
    }

    // ---------------------------------------------------------------- one person, two records

    @Transactional(readOnly = true)
    public List<PatientView> duplicatesOf(Actor actor, UUID patientId) {
        access.requireAnywhere(actor, Permission.PATIENT_MERGE, "patient.duplicates", "patient");
        PatientView p = row(patientId);
        return jdbc.sql(SELECT + " where p.id in (:ids) order by p.created_at")
                .param("ids", orNobody(duplicateIds(p.givenName(), p.familyName(), p.mobile(), p.birthDate(), patientId)))
                .query(PatientView.class).list();
    }

    private static List<UUID> orNobody(List<UUID> ids) {
        return ids.isEmpty() ? List.of(new UUID(0, 0)) : ids;
    }

    /**
     * Joins a second registration of the same person into the one that stays. All visits, bills and other records move;
     * the closed record keeps its number, so searching for it leads to the one that stayed.
     */
    @Transactional
    public PatientView merge(Actor actor, UUID keepId, PatientModels.MergePatient cmd) {
        access.requireAnywhere(actor, Permission.PATIENT_MERGE, "patient.merge", "patient");
        UUID goneId = cmd.duplicateId();
        if (keepId.equals(goneId)) {
            throw new RuleViolationException("patient.merge.same", "Choose two different records");
        }
        // Always in the same order, so two people merging at once cannot block each other.
        jdbc.sql("select id from patient.patient where id in (:ids) order by id for update").param("ids", List.of(keepId, goneId))
                .query(UUID.class).list();
        PatientView keep = row(keepId);
        PatientView gone = row(goneId);
        requireActive(keep);
        requireActive(gone);
        if (keep.version() != cmd.expectedVersion() || gone.version() != cmd.duplicateVersion()) {
            throw new ConflictException("patient.changed", "Someone else changed one of these patients. Reload and try again.");
        }
        boolean sexDiffers = !keep.sex().equals(gone.sex()) && !"UNKNOWN".equals(keep.sex()) && !"UNKNOWN".equals(gone.sex());
        boolean birthDiffers = keep.birthDate() != null && gone.birthDate() != null && !keep.birthDateEstimated()
                && !gone.birthDateEstimated() && !keep.birthDate().equals(gone.birthDate());
        if ((sexDiffers || birthDiffers) && !cmd.confirmDifferences()) {
            throw new RuleViolationException("patient.merge.differences", "The sex or date of birth is different. Check that this is one person, then confirm");
        }
        if (keep.abhaNumber() != null && gone.abhaNumber() != null && !keep.abhaNumber().equals(gone.abhaNumber())) {
            throw new RuleViolationException("patient.merge.abha", "The two records have different ABHA numbers, so they look like two people");
        }
        Map<String, List<UUID>> moved = new java.util.TreeMap<>();
        movers.forEach(m -> moved.putAll(m.move(goneId, keepId)));
        moved.put("patient.consent", PatientRecordMover.moveRows(jdbc, "patient.consent", goneId, keepId));
        moved.put("patient.allergy", PatientRecordMover.moveRows(jdbc, "patient.allergy", goneId, keepId));
        moved.values().removeIf(List::isEmpty);
        jdbc.sql("""
                insert into patient.merge (tenant_id, from_id, into_id, reason, before_from, before_into, moved, merged_by)
                select :t, f.id, k.id, :r, to_jsonb(f), to_jsonb(k), :m, :by from patient.patient f, patient.patient k
                where f.id = :from and k.id = :into
                """).param("t", actor.tenantId()).param("r", cmd.reason().trim()).param("m", moved.toString()).param("by", actor.userId())
                .param("from", goneId).param("into", keepId).update();
        // The ABHA number is unique: free it before the record that stays takes it.
        jdbc.sql("update patient.patient set status = 'MERGED', merged_into_id = :k, abha_number = null, version = version + 1 where id = :g")
                .param("k", keepId).param("g", goneId).update();
        // Older merges into the closed record follow it.
        jdbc.sql("update patient.patient set merged_into_id = :k where merged_into_id = :g").param("k", keepId).param("g", goneId).update();
        jdbc.sql("""
                update patient.patient k set mobile = coalesce(k.mobile, g.mobile), email = coalesce(k.email, g.email),
                    address_line = coalesce(k.address_line, g.address_line), city = coalesce(k.city, g.city), state = coalesce(k.state, g.state),
                    pincode = coalesce(k.pincode, g.pincode), abha_number = coalesce(k.abha_number, :abha),
                    guardian_name = coalesce(k.guardian_name, g.guardian_name),
                    emergency_contact_name = case when k.emergency_contact_phone is null then g.emergency_contact_name else k.emergency_contact_name end,
                    emergency_contact_phone = coalesce(k.emergency_contact_phone, g.emergency_contact_phone),
                    birth_date = case when k.birth_date is null or (k.birth_date_estimated and not g.birth_date_estimated and g.birth_date is not null)
                                      then g.birth_date else k.birth_date end,
                    birth_date_estimated = case when k.birth_date is null or (k.birth_date_estimated and not g.birth_date_estimated and g.birth_date is not null)
                                                then g.birth_date_estimated else k.birth_date_estimated end,
                    version = k.version + 1
                from patient.patient g where k.id = :k and g.id = :g
                """).param("abha", gone.abhaNumber()).param("k", keepId).param("g", goneId).update();
        Map<String, Integer> counts = new HashMap<>();
        moved.forEach((table, ids) -> counts.put(table, ids.size()));
        audit.record(AuditEntry.success(actor, "patient.merge", "patient", keepId, Scope.centre(keep.registeredCentreId()),
                Map.of("kept", keep.uhid(), "closed", gone.uhid(), "reason", cmd.reason(), "moved", counts)));
        return row(keepId);
    }

    private static void requireActive(PatientView p) {
        if ("MERGED".equals(p.status())) {
            throw new RuleViolationException("patient.merged", p.uhid() + " was joined into " + p.mergedIntoUhid() + "; open that record");
        }
    }

    // ---------------------------------------------------------------- consent

    /** Newest first; the first entry of each kind is the one in force. */
    @Transactional(readOnly = true)
    public List<PatientModels.ConsentView> consents(Actor actor, UUID patientId) {
        access.requireAnywhere(actor, Permission.PATIENT_READ, "patient.consent.list", "patient");
        return consentRows(patientId);
    }

    @Transactional
    public List<PatientModels.ConsentView> recordConsent(Actor actor, UUID patientId, PatientModels.RecordConsent cmd) {
        access.requireAnywhere(actor, Permission.PATIENT_REGISTER, "patient.consent.record", "patient");
        PatientView p = row(patientId);
        requireActive(p);
        jdbc.sql("""
                insert into patient.consent (tenant_id, patient_id, kind, granted, method, given_by, recorded_by)
                values (:t, :p, :k, :g, :m, :gb, :by)""").param("t", actor.tenantId()).param("p", patientId).param("k", cmd.kind())
                .param("g", cmd.granted()).param("m", cmd.method()).param("gb", blank(cmd.givenBy())).param("by", actor.userId()).update();
        audit.record(AuditEntry.success(actor, "patient.consent.record", "patient", patientId, Scope.centre(p.registeredCentreId()),
                Map.of("uhid", p.uhid(), "kind", cmd.kind(), "granted", cmd.granted())));
        return consentRows(patientId);
    }

    private List<PatientModels.ConsentView> consentRows(UUID patientId) {
        return jdbc.sql("""
                select c.id, c.kind, c.granted, c.method, c.given_by,
                       (select trim(wp.given_name || ' ' || wp.family_name) from iam.user_account ua join workforce.person wp on wp.id = ua.person_id
                        where ua.id = c.recorded_by) as recorded_by_name, c.recorded_at
                from patient.consent c where c.patient_id = :p order by c.recorded_at desc, c.id desc
                """).param("p", patientId).query(PatientModels.ConsentView.class).list();
    }

    // ---------------------------------------------------------------- queries

    @Transactional(readOnly = true)
    public List<PatientView> search(Actor actor, String query, Integer limit) {
        access.requireAnywhere(actor, Permission.PATIENT_READ, "patient.search", "patient");
        int max = limit == null ? 50 : Math.max(1, Math.min(limit, 200));
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return jdbc.sql(SELECT + " where p.status <> 'MERGED' order by p.created_at desc limit :max").param("max", max).query(PatientView.class).list();
        }
        String digits = q.replaceAll("[^0-9]", "");
        return jdbc.sql(SELECT + """
                 where p.status <> 'MERGED' and (p.uhid = upper(:q) or upper(p.old_number) = upper(:q)
                    or p.id in (select m.merged_into_id from patient.patient m where m.uhid = upper(:q) or upper(m.old_number) = upper(:q))
                    or lower(p.given_name || ' ' || p.family_name) like :name
                    or lower(p.family_name) like :name
                    or (length(:digits) >= 4 and regexp_replace(coalesce(p.mobile, ''), '[^0-9]', '', 'g') like :mobile)
                    or (length(:digits) >= 4 and p.uhid like :uhidSuffix))
                 order by (p.uhid = upper(:q)) desc, (upper(p.old_number) = upper(:q)) desc nulls last, p.given_name, p.family_name limit :max
                """).param("q", q).param("name", q.toLowerCase() + "%").param("digits", digits)
                .param("mobile", "%" + digits + "%").param("uhidSuffix", "%" + digits).param("max", max)
                .query(PatientView.class).list();
    }

    @Transactional(readOnly = true)
    public PatientView view(Actor actor, UUID patientId) {
        access.requireAnywhere(actor, Permission.PATIENT_READ, "patient.view", "patient");
        PatientView p = row(patientId);
        audit.recordIndependently(AuditEntry.success(actor, "patient.view", "patient", patientId, null, Map.of("uhid", p.uhid())));
        return p;
    }

    private PatientView row(UUID id) {
        return jdbc.sql(SELECT + " where p.id = :id").param("id", id).query(PatientView.class).optional()
                .orElseThrow(() -> new NotFoundException("Patient not found"));
    }

    private List<String> possibleDuplicates(String given, String family, String mobile, LocalDate birthDate, UUID except) {
        return jdbc.sql("select uhid || ' ' || trim(given_name || ' ' || family_name) from patient.patient where id in (:ids) order by created_at")
                .param("ids", orNobody(duplicateIds(given, family, mobile, birthDate, except))).query(String.class).list();
    }

    private List<UUID> duplicateIds(String given, String family, String mobile, LocalDate birthDate, UUID except) {
        String digits = mobile == null ? "" : mobile.replaceAll("[^0-9]", "");
        return jdbc.sql("""
                select id from patient.patient
                where status <> 'MERGED' and (cast(:except as uuid) is null or id <> cast(:except as uuid)) and (
                    (length(:digits) >= 6 and regexp_replace(coalesce(mobile, ''), '[^0-9]', '', 'g') = :digits
                        and lower(given_name) = lower(:given))
                    or (cast(:birth as date) is not null and birth_date = cast(:birth as date) and lower(given_name) = lower(:given)
                        and lower(family_name) = lower(:family)))
                limit 5
                """).param("except", except).param("digits", digits).param("given", given.trim())
                .param("family", family == null ? "" : family.trim()).param("birth", birthDate)
                .query(UUID.class).list();
    }

    private static LocalDate birthDate(LocalDate birthDate, Integer ageYears) {
        if (birthDate != null) {
            if (birthDate.isAfter(BusinessTime.today())) {
                throw new RuleViolationException("patient.birth-date-future", "Date of birth cannot be in the future");
            }
            return birthDate;
        }
        return ageYears == null ? null : BusinessTime.today().minusYears(ageYears);
    }

    private static Map<String, Object> fields(String given, String family, String sex, LocalDate birth, boolean estimated,
                                              String mobile, String email, String address, String city, String state,
                                              String pincode, String abha, String guardian, String ecName, String ecPhone) {
        Map<String, Object> p = new HashMap<>();
        p.put("given", given.trim());
        p.put("family", family == null ? "" : family.trim());
        p.put("sex", sex);
        p.put("birth", birth);
        p.put("estimated", estimated);
        p.put("mobile", blank(mobile));
        p.put("email", blank(email));
        p.put("address", blank(address));
        p.put("city", blank(city));
        p.put("state", blank(state));
        p.put("pincode", blank(pincode));
        p.put("abha", blank(abha));
        p.put("guardian", blank(guardian));
        p.put("ecName", blank(ecName));
        p.put("ecPhone", blank(ecPhone));
        return p;
    }

    static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
