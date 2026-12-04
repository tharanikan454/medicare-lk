package com.medicarelk.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteConstraintException;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.medicarelk.app.domain.Inputs;
import com.medicarelk.app.domain.Inputs.Invalid;
import com.medicarelk.app.notifications.Reminders;
import com.medicarelk.app.security.Secrets;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.medicarelk.app.data.Records.*;
import static com.medicarelk.app.domain.ClinicTime.*;

public final class ClinicRepository {
    public static final String DOCTOR = DemoCatalog.DOCTOR, LAB = DemoCatalog.LAB, PACKAGE = DemoCatalog.PACKAGE;
    public static final String CONFIRMED = "CONFIRMED", CANCELLED = "CANCELLED", COMPLETED = "COMPLETED";
    private static final String TOKEN = "token";
    private final Context context;
    private final ClinicDb db;
    private final ClinicDao dao;
    private final SharedPreferences session;

    public ClinicRepository(Context context, ClinicDb db) {
        this.context = context.getApplicationContext();
        this.db = db;
        dao = db.clinic();
        session = context.getSharedPreferences("medicare_session", Context.MODE_PRIVATE);
    }

    public record Account(long id, String name, String email, String phone, String birthDate, String photo) {}
    public record Note(long id, String category, String body) {}
    public record Search(String kind, String query, String city, String specialty, long facility,
                         String mode, int min, int max, int horizon) {}
    public record Stats(int total, int upcoming, int completed) {}
    public record Booking(Visit visit, List<AppointmentEvent> events) {}
    public record Directory(List<Result> services, List<Facility> facilities) {}
    public record Settings(boolean reminders, boolean dayBefore, boolean hourBefore, boolean health,
                           boolean offers, boolean haptics, boolean reducedMotion) {}

    public void prepare() { DemoCatalog.maintain(db, today()); }

    public Account restore() {
        Patient owner = activePatient();
        if (owner == null) {
            session.edit().remove(TOKEN).apply();
            return null;
        }
        refresh(owner.id);
        return account(owner);
    }

    public boolean ownsActiveSession(long id) {
        Patient patient = activePatient();
        return patient != null && patient.id == id;
    }

    private Patient activePatient() {
        String value = session.getString(TOKEN, null);
        if (value == null) return null;
        try {
            return dao.session(Secrets.digest(Secrets.decrypt(value, "session")));
        } catch (IllegalStateException unreadable) {
            return null;
        }
    }

    private Patient require() {
        Patient owner = activePatient();
        if (owner == null) throw new Invalid("Your session has ended. Please sign in again.");
        return owner;
    }

    private Account account(Patient patient) {
        Profile info = dao.profile(patient.id);
        return new Account(patient.id, info.name, patient.email, patient.phone, info.birthDate, info.photo);
    }

    public Account signIn(String identifier, String password) {
        String normalized = Inputs.identifier(identifier);
        if (normalized == null || password.isEmpty() || password.length() > 128)
            throw new Invalid("Enter your registered contact details and password.");
        Patient owner = dao.patient(normalized);
        if (owner == null || !Secrets.verifies(password, owner.passwordHash))
            throw new Invalid("Check your contact details and password.");
        String token = Secrets.randomToken(32);
        String encrypted = Secrets.encrypt(token, "session");
        owner.sessionHash = Secrets.digest(token);
        dao.update(owner);
        if (!session.edit().putString(TOKEN, encrypted).commit()) {
            dao.closeSession(owner.id, owner.sessionHash);
            throw new Invalid("The device could not save your session. Try signing in again.");
        }
        refresh(owner.id);
        return account(owner);
    }

    public String register(String name, String email, String phone, String password, String confirm) {
        prepare();
        String cleanName = Inputs.required(name, "your full name", 100);
        String cleanEmail = Inputs.email(email);
        String cleanPhone = Inputs.phone(phone);
        ensureContact(cleanEmail, cleanPhone);
        Inputs.password(password, confirm);
        String recovery = Secrets.randomToken(24);
        Patient owner = new Patient();
        owner.email = cleanEmail;
        owner.phone = cleanPhone;
        owner.passwordHash = Secrets.password(password);
        owner.recoveryHash = Secrets.digest(recovery);
        owner.created = now();
        db.runInTransaction(() -> {
            checkUnique(cleanEmail, cleanPhone, 0);
            owner.id = dao.insert(owner);
            Profile profile = new Profile();
            profile.patientId = owner.id;
            profile.name = cleanName;
            profile.updated = owner.created;
            dao.insert(profile);
            Preferences prefs = new Preferences();
            prefs.patientId = owner.id;
            dao.insert(prefs);
            updateContentNotices(prefs);
        });
        return recovery;
    }

    public String recover(String identifier, String provided, String password, String confirm) {
        String value = Inputs.identifier(identifier);
        if (value == null || provided.trim().isEmpty()) throw new Invalid("Enter your account identifier and recovery code.");
        Inputs.password(password, confirm);
        String replacement = Secrets.randomToken(24);
        return db.runInTransaction(() -> {
            Patient owner = dao.patient(value);
            if (owner == null || !Secrets.matchesDigest(provided.trim(), owner.recoveryHash))
                throw new Invalid("The account details or recovery code are incorrect.");
            owner.passwordHash = Secrets.password(password);
            owner.recoveryHash = Secrets.digest(replacement);
            owner.sessionHash = null;
            dao.update(owner);
            return replacement;
        });
    }

    public String changePassword(String existing, String password, String confirm) {
        Patient owner = require();
        if (existing.length() > 128 || !Secrets.verifies(existing, owner.passwordHash))
            throw new Invalid("Enter your current password.");
        Inputs.password(password, confirm);
        String replacement = Secrets.randomToken(24);
        owner.passwordHash = Secrets.password(password);
        owner.recoveryHash = Secrets.digest(replacement);
        owner.sessionHash = null;
        dao.update(owner);
        session.edit().remove(TOKEN).apply();
        Reminders.clearVisible(context);
        return replacement;
    }

    public void logout() {
        Patient owner = activePatient();
        if (owner != null) dao.closeSession(owner.id, owner.sessionHash);
        session.edit().remove(TOKEN).apply();
        Reminders.clearVisible(context);
    }

    private void checkUnique(String email, String phone, long current) {
        Patient emailOwner = email == null ? null : dao.patient(email);
        if (emailOwner != null && emailOwner.id != current) throw new Invalid("This email address is already registered.");
        Patient phoneOwner = phone == null ? null : dao.patient(phone);
        if (phoneOwner != null && phoneOwner.id != current) throw new Invalid("This phone number is already registered.");
    }

    private static void ensureContact(String email, String phone) {
        if (email == null && phone == null) throw new Invalid("Enter an email address or Sri Lankan phone number.");
    }

    public Account updateProfile(String name, String email, String phone, String birthDate) {
        String cleanName = Inputs.required(name, "your full name", 100);
        String cleanEmail = Inputs.email(email);
        String cleanPhone = Inputs.phone(phone);
        ensureContact(cleanEmail, cleanPhone);
        LocalDate birthday;
        try {
            birthday = birthDate.trim().isEmpty() ? null : LocalDate.parse(birthDate);
        } catch (java.time.format.DateTimeParseException error) {
            throw new Invalid("Choose a valid date of birth.");
        }
        if (birthday != null && (birthday.isAfter(today()) || birthday.getYear() < 1900))
            throw new Invalid("Choose a valid date of birth.");
        return db.runInTransaction(() -> {
            Patient owner = require();
            checkUnique(cleanEmail, cleanPhone, owner.id);
            owner.email = cleanEmail;
            owner.phone = cleanPhone;
            dao.update(owner);
            Profile profile = dao.profile(owner.id);
            profile.name = cleanName;
            profile.birthDate = birthday == null ? null : birthday.toString();
            profile.updated = now();
            dao.update(profile);
            return account(owner);
        });
    }

    public Account updatePhoto(Uri uri) {
        Patient owner = require();
        Profile profile = dao.profile(owner.id);
        File original = profile.photo == null ? null : new File(profile.photo);
        File replacement = null;
        try {
            if (uri != null) {
                Bitmap image;
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), uri),
                            (decoder, info, src) -> {
                                int size = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                                decoder.setTargetSampleSize(Math.max(1, (size + 511) / 512));
                                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            });
                } else {
                    BitmapFactory.Options size = new BitmapFactory.Options();
                    size.inJustDecodeBounds = true;
                    try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
                        BitmapFactory.decodeStream(stream, null, size);
                    }
                    size.inJustDecodeBounds = false;
                    size.inSampleSize = Math.max(1, (Math.max(size.outWidth, size.outHeight) + 511) / 512);
                    try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
                        image = BitmapFactory.decodeStream(stream, null, size);
                    }
                }
                if (image == null) throw new Invalid("Choose a supported picture.");
                replacement = File.createTempFile("photo-" + owner.id + "-", ".jpg", context.getFilesDir());
                try (FileOutputStream out = new FileOutputStream(replacement)) {
                    if (!image.compress(Bitmap.CompressFormat.JPEG, 86, out)) throw new Invalid("The image could not be saved.");
                } finally {
                    image.recycle();
                }
            }
            profile.photo = replacement == null ? null : replacement.getAbsolutePath();
            profile.updated = now();
            dao.update(profile);
        } catch (Exception error) {
            if (replacement != null) replacement.delete();
            throw new Invalid("The image could not be saved. Try another picture.");
        }
        if (original != null) original.delete();
        return account(owner);
    }

    public void deleteAccount(String password) {
        Patient owner = require();
        if (password.length() > 128 || !Secrets.verifies(password, owner.passwordHash)) throw new Invalid("Enter your current password.");
        Profile info = dao.profile(owner.id);
        db.runInTransaction(() -> { dao.deletePatient(owner.id); });
        session.edit().remove(TOKEN).apply();
        if (info.photo != null) new File(info.photo).delete();
        Reminders.cancelAccount(context, owner.id);
        Reminders.clearVisible(context);
    }

    public List<Note> notes() {
        long patient = require().id;
        List<Note> records = new ArrayList<>();
        for (MedicalNote note : dao.notes(patient))
            records.add(new Note(note.id, note.category, Secrets.decrypt(note.encryptedNote, "note:" + patient)));
        return records;
    }

    public void saveNote(long id, String category, String body) {
        String clean = Inputs.required(body, "a medical note", 3000);
        Patient owner = require();
        MedicalNote note = id == 0 ? new MedicalNote() : dao.note(owner.id, id);
        if (note == null) throw new Invalid("This medical note is unavailable.");
        note.patientId = owner.id;
        note.category = Inputs.required(category, "a category", 50);
        note.encryptedNote = Secrets.encrypt(clean, "note:" + owner.id);
        note.updated = now();
        if (id == 0) {
            note.created = note.updated;
            dao.insert(note);
        } else {
            dao.update(note);
        }
    }

    public void deleteNote(long id) {
        if (dao.deleteNote(require().id, id) != 1) throw new Invalid("This medical note is unavailable.");
    }

    public Directory search(Search search, boolean includeFacilities) {
        require();
        prepare();
        String q = search.query.trim().toLowerCase(Locale.ROOT);
        long until = search.horizon == 0 ? 0 : millis(today().plusDays(search.horizon)) - 1;
        List<Result> services = "facility".equals(search.kind) ? java.util.Collections.emptyList()
                : dao.catalog(now(), search.kind, q, search.city, search.specialty, search.facility,
                        search.mode, search.min, search.max, until);
        return new Directory(services, includeFacilities ? dao.facilities(q, search.city) : java.util.Collections.emptyList());
    }

    public List<String> cities() { require(); return dao.cities(); }
    public List<String> specialties() { require(); return dao.specialties(); }
    public Result offering(long id) {
        require();
        prepare();
        Result result = dao.offering(id, now(), "");
        if (result == null) throw new Invalid("This service is currently unavailable.");
        return result;
    }
    public List<Result> alternatives(long service) { require(); return dao.alternatives(service, now(), ""); }
    public Facility facility(long id) {
        require();
        Facility facility = dao.facility(id);
        if (facility == null) throw new Invalid("This facility is currently unavailable.");
        return facility;
    }
    public List<String> included(long id) { require(); return dao.included(id); }
    public List<Slot> month(long offering, String mode, YearMonth month) {
        require();
        prepare();
        return dao.slots(offering, mode, millis(month.atDay(1)), millis(month.plusMonths(1).atDay(1)), now());
    }

    public Visit book(long offering, long slotId, String mode, long reschedule) {
        Patient owner = require();
        Visit visit;
        try {
            visit = db.runInTransaction(() -> {
                long at = now();
                Slot slot = dao.slot(slotId);
                Result service = dao.offering(offering, at, mode);
                if (service == null || slot == null || slot.offeringId != offering || !slot.enabled
                        || slot.starts <= at || !slot.mode.equals(mode)
                        || (!IN_PERSON.equals(mode) && !(ONLINE.equals(mode) && service.online && DOCTOR.equals(service.kind)))
                        || dao.reserved(slotId))
                    throw new Invalid("This time is no longer available. Choose another time.");
                if (reschedule == 0 && DOCTOR.equals(service.kind) && service.catalogRank == 0)
                    throw new Invalid("This doctor is no longer listed for new appointments.");
                if (dao.overlaps(owner.id, reschedule, slot.starts, slot.ends))
                    throw new Invalid("You already have an appointment during this time.");
                Appointment row;
                if (reschedule == 0) {
                    row = new Appointment();
                    row.patientId = owner.id;
                    row.reference = reference("MK");
                    row.status = CONFIRMED;
                    row.feeCents = service.feeCents;
                    row.created = at;
                } else {
                    row = editable(owner.id, reschedule, at);
                    if (dao.slot(row.slotId).offeringId != offering)
                        throw new Invalid("Choose a new time for the same service and facility.");
                }
                row.slotId = slot.id;
                row.reservedSlotId = slot.id;
                row.updated = at;
                if (reschedule == 0) row.id = dao.insert(row);
                else dao.update(row);
                recordEvent(row, reschedule == 0 ? "Booked" : "Rescheduled", at);
                notice(owner.id, row.id, null, false, null, "Bookings",
                        reschedule == 0 ? "Appointment confirmed" : "Appointment rescheduled",
                        "Booking " + row.reference + " · " + date(slot.starts) + " at " + time(slot.starts), at);
                return dao.visit(owner.id, row.id);
            });
        } catch (SQLiteConstraintException error) {
            throw new Invalid("This time is no longer available. Choose another time.");
        }
        Reminders.plan(context, owner.id, visit, dao.preferences(owner.id));
        return visit;
    }

    private Appointment editable(long patient, long id, long at) {
        Appointment row = dao.appointment(patient, id);
        if (row == null || !CONFIRMED.equals(row.status) || dao.slot(row.slotId).starts <= at)
            throw new Invalid("This appointment can no longer be changed.");
        return row;
    }

    public void cancel(long id) {
        long patient = require().id;
        db.runInTransaction(() -> {
            long at = now();
            Appointment row = editable(patient, id, at);
            row.status = CANCELLED;
            row.reservedSlotId = null;
            row.updated = at;
            dao.update(row);
            recordEvent(row, "Cancelled", at);
            notice(patient, id, null, false, null, "Bookings", "Appointment cancelled",
                    "Booking " + row.reference + " was cancelled. The time was released.", at);
        });
        Reminders.cancel(context, patient, id);
    }

    private void recordEvent(Appointment appointment, String action, long at) {
        AppointmentEvent row = new AppointmentEvent();
        row.appointmentId = appointment.id;
        row.slotId = appointment.slotId;
        row.action = action;
        row.created = at;
        dao.insert(row);
    }

    private void finishElapsed(long patient) {
        db.runInTransaction(() -> {
            long at = now();
            for (Visit visit : dao.elapsed(patient, at)) {
                Appointment appointment = dao.appointment(patient, visit.id);
                appointment.status = COMPLETED;
                appointment.reservedSlotId = null;
                appointment.updated = at;
                dao.update(appointment);
                recordEvent(appointment, "Time elapsed · local status", at);
            }
        });
    }

    private void refresh(long patient) {
        prepare();
        finishElapsed(patient);
        Preferences prefs = dao.preferences(patient);
        updateContentNotices(prefs);
        for (Visit visit : dao.visits(patient, CONFIRMED)) Reminders.ensure(context, patient, visit, prefs);
    }

    public List<Visit> visits(String status) {
        long owner = require().id;
        finishElapsed(owner);
        return dao.visits(owner, status);
    }

    public Booking booking(long id) {
        long owner = require().id;
        finishElapsed(owner);
        Visit visit = dao.visit(owner, id);
        if (visit == null) throw new Invalid("This appointment is unavailable.");
        return new Booking(visit, dao.events(owner, id));
    }

    public Stats stats() {
        long owner = require().id;
        finishElapsed(owner);
        return new Stats(dao.count(owner), dao.visits(owner, CONFIRMED).size(), dao.visits(owner, COMPLETED).size());
    }

    public List<Notice> notices(String category) {
        long id = require().id;
        updateContentNotices(dao.preferences(id));
        return dao.notices(id, category);
    }

    public int unread() { return dao.unread(require().id); }

    public Notice openNotice(long id) {
        long patient = require().id;
        Notice notice = dao.notice(patient, id);
        if (notice == null) throw new Invalid("This notification is unavailable.");
        dao.markRead(patient, id);
        return notice;
    }
    public void markAllRead() { dao.markRead(require().id, 0); }

    public Settings settings() {
        Preferences p = dao.preferences(require().id);
        return new Settings(p.reminders, p.dayBefore, p.hourBefore, p.health, p.offers, p.haptics, p.reducedMotion);
    }

    public void saveSettings(Settings settings) {
        Preferences p = dao.preferences(require().id);
        p.reminders = settings.reminders;
        p.dayBefore = settings.dayBefore;
        p.hourBefore = settings.hourBefore;
        p.health = settings.health;
        p.offers = settings.offers;
        p.haptics = settings.haptics;
        p.reducedMotion = settings.reducedMotion;
        dao.update(p);
        updateContentNotices(p);
        for (Visit visit : dao.visits(p.patientId, CONFIRMED)) Reminders.plan(context, p.patientId, visit, p);
    }

    private void updateContentNotices(Preferences prefs) {
        long at = now();
        if (prefs.health) {
            notice(prefs.patientId, null, 3L, false, "health:walk", "Health",
                    "Health tip · make time for a walk", "Explore a simple idea for comfortable movement.", at);
            notice(prefs.patientId, null, 5L, false, "health:vaccines", "Health",
                    "Vaccination awareness", "Keep your vaccination records available for your next visit.", at);
        }
        if (prefs.offers) {
            notice(prefs.patientId, null, 1L, true, "offers:seasonal", "Offers",
                    "Seasonal check-up offer", "Preview a fictional wellness package.", at);
            notice(prefs.patientId, null, 2L, true, "offers:heart", "Offers",
                    "Health promotion", "Explore a sample heart health package.", at);
        }
    }

    public long reminder(long patient, long visitId, long starts, long minutes) {
        return db.runInTransaction(() -> {
            Preferences p = dao.preferences(patient);
            Visit visit = dao.visit(patient, visitId);
            long at = now();
            if (p == null || !p.reminders || (minutes == 60 && !p.hourBefore) || (minutes == 1440 && !p.dayBefore)
                    || visit == null || !CONFIRMED.equals(visit.status) || visit.starts != starts || starts <= at)
                return -1L;
            return notice(patient, visitId, null, false, "reminder:" + visitId + ":" + starts + ":" + minutes,
                    "Bookings", "Upcoming appointment reminder",
                    "Booking " + visit.reference + " is scheduled for " + date(starts) + " at " + time(starts) + ".", at);
        });
    }

    private long notice(long patient, Long appointment, Long article, boolean promotion, String key,
                        String category, String title, String message, long at) {
        Notice row = new Notice();
        row.patientId = patient;
        row.appointmentId = appointment;
        row.articleId = article;
        row.promotion = promotion;
        row.eventKey = key;
        row.category = category;
        row.title = title;
        row.message = message;
        row.created = at;
        return dao.insert(row);
    }

    public List<Tip> tips(String category) { require(); return dao.tips(category); }
    public List<String> tipCategories() { require(); return dao.tipCategories(); }
    public Tip tip(long id) { require(); return dao.tip(id); }
    public List<Promotion> promotions() { require(); return dao.promotions(); }
    public Promotion promotion(long id) { require(); return dao.promotion(id); }
    public List<Faq> faqs(String query) { require(); return dao.faqs(query.trim().toLowerCase(Locale.ROOT)); }

    public String support(String subject, String category, String message) {
        long patient = require().id;
        SupportRequest row = new SupportRequest();
        row.patientId = patient;
        row.reference = reference("SUP");
        row.subject = Inputs.required(subject, "a subject", 100);
        row.category = Inputs.required(category, "a category", 50);
        row.message = Secrets.encrypt(Inputs.required(message, "your message", 2000), "support:" + patient);
        row.created = now();
        dao.insert(row);
        return row.reference;
    }

    public List<SupportRequest> requests() {
        long owner = require().id;
        List<SupportRequest> requests = dao.requests(owner);
        for (SupportRequest row : requests) row.message = Secrets.decrypt(row.message, "support:" + owner);
        return requests;
    }

    private static String reference(String prefix) {
        return prefix + "-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12)
                .toUpperCase(Locale.ROOT);
    }
}
