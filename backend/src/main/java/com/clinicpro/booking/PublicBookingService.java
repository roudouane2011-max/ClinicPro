package com.clinicpro.booking;

import com.clinicpro.domain.ClinicSetting;
import com.clinicpro.domain.Patient;
import com.clinicpro.domain.Visit;
import com.clinicpro.repo.ClinicSettingRepository;
import com.clinicpro.repo.PatientRepository;
import com.clinicpro.repo.VisitRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * The public booking write path (Phase 3, Item C1). Everything a stranger
 * on the internet can cause the system to store goes through here, so all
 * validation is server-side and strict:
 *
 *  - NAME: required; split on the FIRST space — the first token becomes
 *    firstName, the remainder lastName (a single word fills both). Each
 *    part must fit the patient columns (64 chars).
 *  - PHONE: Algerian mobile only. Spaces/dashes are stripped; the local
 *    form 0[567]XXXXXXXX and the international forms +213 / 00213 / 213
 *    are accepted and normalized to the local 0-form, which is also the
 *    stored form for patients created here.
 *  - PATIENT MATCHING: by phone — an active patient whose phone or phone2
 *    ends with the same last 9 digits is reused AS IS (the submitted name
 *    never overwrites the file); otherwise a new patient file is created
 *    (coverage NONE, no medical content of any kind).
 *  - DATE: today .. today+14 (the bookable window the info endpoint
 *    advertises). TIME: required, H:mm 24h.
 *  - ANTI-ABUSE: at most {@link #MAX_ACTIVE_PER_DAY} still-active PUBLIC
 *    bookings per patient per day (the per-IP limit and the honeypot live
 *    in the controller).
 *
 * No @Transactional here: repository calls are individually transactional,
 * the same discipline as the controllers (single-file SQLite).
 */
@Service
public class PublicBookingService {

    public static final int WINDOW_DAYS = 14;
    public static final int MAX_ACTIVE_PER_DAY = 3;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("H:mm");
    private static final List<Visit.VisitStatus> ACTIVE_STATUSES = List.of(
            Visit.VisitStatus.BOOKED, Visit.VisitStatus.WAITING, Visit.VisitStatus.IN_CONSULT);

    private final PatientRepository patientRepository;
    private final VisitRepository visitRepository;
    private final ClinicSettingRepository settingRepository;
    private final Object fileNoLock = new Object();

    public PublicBookingService(PatientRepository patientRepository,
                                VisitRepository visitRepository,
                                ClinicSettingRepository settingRepository) {
        this.patientRepository = patientRepository;
        this.visitRepository = visitRepository;
        this.settingRepository = settingRepository;
    }

    /** Validates the submission, matches/creates the patient, stores the BOOKED visit. */
    public Visit book(String fullName, String phoneRaw, String birthDateRaw,
                      String dateRaw, String timeRaw, String reasonRaw) {
        String[] name = splitName(fullName);
        String phone = normalizePhone(phoneRaw);
        if (phone == null) {
            throw new BookingException(400, "INVALID_PHONE");
        }
        LocalDate date = parseDate(dateRaw);
        LocalDate today = LocalDate.now();
        if (date.isBefore(today) || date.isAfter(today.plusDays(WINDOW_DAYS))) {
            throw new BookingException(400, "INVALID_DATE")
                    .with("min", today.toString()).with("max", today.plusDays(WINDOW_DAYS).toString());
        }
        LocalTime time = parseTime(timeRaw);
        LocalDate birthDate = parseBirthDate(birthDateRaw);
        String reason = reasonRaw == null ? null : reasonRaw.trim();
        if (reason != null) {
            if (reason.isEmpty()) {
                reason = null;
            } else if (reason.length() > 255) {
                reason = reason.substring(0, 255); // the visit reason column's width
            }
        }

        Patient patient = matchPatient(phone);
        if (patient == null) {
            patient = createPatient(name[0], name[1], phone, birthDate);
        }

        long active = visitRepository.countByPatientIdAndVisitDateAndBookingSourceAndStatusIn(
                patient.getId(), date, Visit.BookingSource.PUBLIC, ACTIVE_STATUSES);
        if (active >= MAX_ACTIVE_PER_DAY) {
            throw new BookingException(400, "DAILY_LIMIT").with("date", date.toString());
        }

        Visit visit = new Visit();
        visit.setPatient(patient);
        visit.setVisitDate(date);
        visit.setAppointmentTime(time);
        visit.setType(Visit.VisitType.APPOINTMENT);
        visit.setStatus(Visit.VisitStatus.BOOKED); // pre-arrival: no queue number yet
        visit.setReason(reason);
        visit.setFeeDzd(defaultFee());
        visit.setBookingSource(Visit.BookingSource.PUBLIC);
        visit.setCreatedBy(null); // no staff account stands behind a public booking
        return visitRepository.save(visit);
    }

    /* ---------- field rules ---------- */

    /** Splits a full name on its first space: [firstName, lastName]. */
    static String[] splitName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new BookingException(400, "INVALID_NAME");
        }
        String name = fullName.trim().replaceAll("\\s+", " ");
        int split = name.indexOf(' ');
        String first = split < 0 ? name : name.substring(0, split);
        String last = split < 0 ? name : name.substring(split + 1).trim();
        if (first.length() > 64 || last.length() > 64) {
            throw new BookingException(400, "INVALID_NAME");
        }
        return new String[]{first, last};
    }

    /** Normalizes an Algerian mobile to the local 0-form, or returns null when invalid.
     *  Public since Phase 3 Item C2: comms/PhoneNumbers reuses this exact rule. */
    public static String normalizePhone(String raw) {
        if (raw == null) {
            return null;
        }
        String p = raw.replaceAll("[\\s\\-().]", "");
        String nine;
        if (p.matches("0[567]\\d{8}")) {
            return p;
        } else if (p.startsWith("+213")) {
            nine = p.substring(4);
        } else if (p.startsWith("00213")) {
            nine = p.substring(5);
        } else if (p.startsWith("213") && p.length() == 12) {
            nine = p.substring(3);
        } else {
            return null;
        }
        return nine.matches("[567]\\d{8}") ? "0" + nine : null;
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BookingException(400, "INVALID_DATE");
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new BookingException(400, "INVALID_DATE");
        }
    }

    private LocalTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BookingException(400, "INVALID_TIME");
        }
        try {
            return LocalTime.parse(raw.trim(), TIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw new BookingException(400, "INVALID_TIME");
        }
    }

    private LocalDate parseBirthDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        LocalDate birthDate;
        try {
            birthDate = LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new BookingException(400, "INVALID_BIRTHDATE");
        }
        if (birthDate.isAfter(LocalDate.now())) {
            throw new BookingException(400, "INVALID_BIRTHDATE");
        }
        return birthDate;
    }

    /* ---------- patient match / create ---------- */

    private Patient matchPatient(String normalizedPhone) {
        String suffix = "%" + normalizedPhone.substring(1); // last 9 digits
        List<Patient> matches = patientRepository.findByPhoneSuffix(suffix, PageRequest.of(0, 1));
        return matches.isEmpty() ? null : matches.get(0);
    }

    private Patient createPatient(String firstName, String lastName, String phone, LocalDate birthDate) {
        Patient patient = new Patient();
        patient.setFirstName(firstName);
        patient.setLastName(lastName);
        patient.setPhone(phone);
        patient.setBirthDate(birthDate);
        patient.setCoverage(Patient.Coverage.NONE);
        // file_no is unique and never reused: compute under a lock, and if the
        // desk created a patient in the same instant (its own lock), retry
        // with the fresh maximum instead of failing the booking.
        synchronized (fileNoLock) {
            for (int attempt = 0; attempt < 3; attempt++) {
                patient.setFileNo(patientRepository.findMaxFileNo() + 1);
                try {
                    return patientRepository.save(patient);
                } catch (DataIntegrityViolationException e) {
                    if (attempt == 2) {
                        throw e;
                    }
                }
            }
        }
        throw new IllegalStateException("unreachable");
    }

    /** Fee snapshot from clinic_settings.default_fee_dzd — the same rule as a desk booking. */
    private Integer defaultFee() {
        ClinicSetting setting = settingRepository.findById("default_fee_dzd").orElse(null);
        if (setting == null || setting.getValue() == null || setting.getValue().isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(setting.getValue().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
