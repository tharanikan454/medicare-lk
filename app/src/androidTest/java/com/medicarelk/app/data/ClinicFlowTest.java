package com.medicarelk.app.data;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.medicarelk.app.domain.Inputs.Invalid;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

import static com.medicarelk.app.data.ClinicRepository.*;
import static com.medicarelk.app.domain.ClinicTime.*;

@RunWith(AndroidJUnit4.class)
public class ClinicFlowTest {
    private static final long FEATURED_OFFER = 3116;
    private static final long SECOND_OFFER = 3217;
    private static final String PASSWORD = "Clinic2026Demo";
    private static final String FIRST = "first@example.test";
    private static final String SECOND = "second@example.test";
    private Context application;
    private Context testContext;
    private ClinicDb db;
    private ClinicRepository repo;
    private String storage;

    @Before public void createDatabase() {
        application = ApplicationProvider.getApplicationContext();
        storage = "instrumentation_" + UUID.randomUUID();
        testContext = isolatedSession(storage);
        db = Room.inMemoryDatabaseBuilder(application, ClinicDb.class).build();
        repo = new ClinicRepository(testContext, db);
        repo.prepare();
    }

    private Context isolatedSession(String name) {
        return new ContextWrapper(application) {
            @Override public SharedPreferences getSharedPreferences(String ignored, int mode) {
                return super.getSharedPreferences(name, mode);
            }
        };
    }

    @After public void closeDatabase() {
        application.deleteSharedPreferences(storage);
        db.close();
    }

    private String create(String email, String phone) {
        return repo.register("Test Patient", email, phone, PASSWORD, PASSWORD);
    }

    private void enter() {
        create(FIRST, "0771234567");
        repo.signIn(FIRST, PASSWORD);
    }

    private Search search(String kind, String q, String city, String specialty, String mode, int days) {
        return new Search(kind, q, city, specialty, 0, mode, 0, Integer.MAX_VALUE, days);
    }

    private List<Records.Slot> times(long offer, String mode) {
        YearMonth month = YearMonth.from(today());
        var available = new ArrayList<>(repo.month(offer, mode, month));
        available.addAll(repo.month(offer, mode, month.plusMonths(1)));
        return available;
    }

    @Test public void authenticatesByEmailAndPhoneAndRotatesRecoveryCode() {
        String original = create(FIRST, "0771234567");
        assertNotEquals(PASSWORD, db.clinic().patient(FIRST).passwordHash);
        assertThrows(Invalid.class, () -> create(FIRST.toUpperCase(Locale.ROOT), "0712345678"));
        assertThrows(Invalid.class, () -> create(SECOND, "+94 77 123 4567"));
        assertThrows(Invalid.class, () -> create("invalid@email", "123"));
        assertThrows(Invalid.class, () -> repo.register("Patient", SECOND, "", PASSWORD, PASSWORD + "1"));
        assertThrows(Invalid.class, () -> repo.signIn(FIRST, "wrong1234"));
        assertThrows(Invalid.class, () -> repo.recover(FIRST, "wrong", "Replace2026", "Replace2026"));
        var account = repo.signIn(" FIRST@EXAMPLE.TEST ", PASSWORD);
        assertEquals(account.id(), new ClinicRepository(testContext, db).restore().id());
        repo.logout();
        assertNull(repo.restore());
        assertEquals(account.id(), repo.signIn("0094771234567", PASSWORD).id());
        String next = repo.recover(FIRST, original, "Replace2026", "Replace2026");
        assertNotEquals(original, next);
        assertNull(repo.restore());
        assertThrows(Invalid.class, () -> repo.recover(FIRST, original, "Replace2027", "Replace2027"));
        assertThrows(Invalid.class, () -> repo.signIn(FIRST, PASSWORD));
        assertEquals(account.id(), repo.signIn(FIRST, "Replace2026").id());
    }

    @Test public void seedsIdempotentlyAndSearchesAcrossLocationSpecialtyAndAvailability() {
        enter();
        var initial = repo.search(search("", "", "", "", "", 0), true);
        repo.prepare();
        var repeat = repo.search(search("", "", "", "", "", 0), true);
        assertEquals(17, repeat.facilities().size());
        assertEquals(40, repeat.services().size());
        assertEquals(initial.services().size(), repeat.services().size());
        assertEquals(10, repo.specialties().size());
        assertEquals(20, repo.tips("").size());
        assertEquals(8, repo.promotions().size());
        assertEquals(15, repo.faqs("").size());
        var doctors = repo.search(search(DOCTOR, "", "", "", "", 0), false).services();
        assertEquals(10, doctors.size());
        assertEquals("Dr. Abishalini Tharanikan", doctors.get(0).name);
        assertEquals(1, doctors.get(0).catalogRank);
        assertEquals("Senior Consultant", doctors.get(0).qualifications);
        assertEquals("Kilinochchi Hospital", doctors.get(0).facility);
        assertEquals(100000, doctors.get(0).feeCents);
        assertTrue(doctors.get(0).description.contains("budget for medicines"));
        assertEquals("Dr. Kajanan Siritharan", doctors.get(1).name);
        assertEquals("Jaffna Hospital", doctors.get(1).facility);
        assertEquals(150000, doctors.get(1).feeCents);
        var found = repo.search(search(DOCTOR, " general physician ", "Kilinochchi", "General Physician", ONLINE, 7), false).services();
        assertEquals(1, found.size());
        assertEquals(FEATURED_OFFER, found.get(0).id);
        assertTrue(found.get(0).online);
        assertNotNull(found.get(0).next);
        var packages = repo.search(search(PACKAGE, "full body", "", "", "", 0), false).services();
        assertEquals(1, packages.size());
        assertEquals(6, repo.included(packages.get(0).serviceId).size());
    }

    @Test public void reservesReschedulesAndCancelsWithHistoryAndNotifications() {
        enter();
        var available = times(FEATURED_OFFER, IN_PERSON);
        var first = available.get(0);
        var second = available.get(1);
        var booked = repo.book(FEATURED_OFFER, first.id, IN_PERSON, 0);
        assertTrue(booked.reference.startsWith("MK-"));
        assertEquals(1, repo.stats().upcoming());
        assertFalse(times(FEATURED_OFFER, IN_PERSON).stream().anyMatch(slot -> slot.id == first.id));
        assertThrows(Invalid.class, () -> repo.book(FEATURED_OFFER, first.id, IN_PERSON, 0));
        assertThrows(Invalid.class, () -> repo.book(SECOND_OFFER, second.id, IN_PERSON, booked.id));
        assertTrue(db.clinic().reserved(first.id));
        var changed = repo.book(FEATURED_OFFER, second.id, IN_PERSON, booked.id);
        assertEquals(booked.reference, changed.reference);
        assertEquals(second.id, changed.slotId);
        assertTrue(times(FEATURED_OFFER, IN_PERSON).stream().anyMatch(slot -> slot.id == first.id));
        repo.cancel(changed.id);
        assertEquals(CANCELLED, repo.booking(changed.id).visit().status);
        assertEquals(3, repo.booking(changed.id).events().size());
        assertEquals(1, repo.visits(CANCELLED).size());
        assertTrue(times(FEATURED_OFFER, IN_PERSON).stream().anyMatch(slot -> slot.id == second.id));
        assertEquals(3, repo.notices("Bookings").size());
        assertThrows(Invalid.class, () -> repo.cancel(changed.id));
        repo.markAllRead();
        assertEquals(0, repo.unread());
    }

    @Test public void validatesModePreventsCrossPatientAccessAndReleasesOnDeletion() {
        enter();
        var result = repo.search(search(LAB, "full blood count", "Colombo", "", "", 0), false).services().get(0);
        var time = times(result.id, IN_PERSON).get(0);
        assertTrue(times(result.id, ONLINE).isEmpty());
        assertThrows(Invalid.class, () -> repo.book(result.id, time.id, ONLINE, 0));
        var booked = repo.book(result.id, time.id, IN_PERSON, 0);
        repo.saveNote(0, "Known allergy", "Private test note");
        long firstNote = repo.notes().get(0).id();
        assertNotEquals("Private test note", db.clinic().note(1, firstNote).encryptedNote);
        repo.logout();
        create(SECOND, "0711234567");
        repo.signIn(SECOND, PASSWORD);
        assertTrue(repo.notes().isEmpty());
        assertThrows(Invalid.class, () -> repo.booking(booked.id));
        assertThrows(Invalid.class, () -> repo.cancel(booked.id));
        assertThrows(Invalid.class, () -> repo.deleteNote(firstNote));
        assertThrows(Invalid.class, () -> repo.book(result.id, time.id, IN_PERSON, 0));
        repo.logout();
        repo.signIn(FIRST, PASSWORD);
        repo.deleteAccount(PASSWORD);
        assertNull(repo.restore());
        assertThrows(Invalid.class, () -> repo.signIn(FIRST, PASSWORD));
        repo.signIn(SECOND, PASSWORD);
        assertTrue(times(result.id, IN_PERSON).stream().anyMatch(slot -> slot.id == time.id));
    }

    @Test public void persistsPreferencesAndNotesAndRejectsInvalidProfileAndSupport() {
        enter();
        assertThrows(Invalid.class, () -> repo.updateProfile("Patient", FIRST, "", today().plusDays(1).toString()));
        assertThrows(Invalid.class, () -> repo.support(" ", "Bookings", "Test"));
        var profile = repo.updateProfile("Updated Name", SECOND, "0771234567", "1998-02-23");
        assertEquals(SECOND, profile.email());
        repo.saveNote(0, "Other note", "Draft note");
        long note = repo.notes().get(0).id();
        repo.saveNote(note, "Medication", "Updated note");
        var prefs = new Settings(false, false, true, false, false, false, true);
        repo.saveSettings(prefs);
        String request = repo.support("Change a booking", "Bookings", "A local example message.");
        var recreated = new ClinicRepository(testContext, db);
        assertEquals("Updated Name", recreated.restore().name());
        assertEquals("Updated note", recreated.notes().get(0).body());
        assertEquals(prefs, recreated.settings());
        assertEquals(request, recreated.requests().get(0).reference);
        assertEquals("A local example message.", recreated.requests().get(0).message);
    }

    @Test public void reminderIsIdempotentAndCancelledOrDisabledVisitsDoNotNotify() {
        enter();
        long owner = repo.restore().id();
        var slots = times(FEATURED_OFFER, ONLINE);
        var visit = repo.book(FEATURED_OFFER, slots.get(0).id, ONLINE, 0);
        assertTrue(repo.reminder(owner, visit.id, visit.starts, 60) > 0);
        assertEquals(-1, repo.reminder(owner, visit.id, visit.starts, 60));
        assertEquals(-1, repo.reminder(owner, visit.id, visit.starts + 60000, 1440));
        repo.saveSettings(new Settings(false, true, true, true, true, true, false));
        assertEquals(-1, repo.reminder(owner, visit.id, visit.starts, 1440));
        repo.cancel(visit.id);
        repo.saveSettings(new Settings(true, true, true, true, true, true, false));
        assertEquals(-1, repo.reminder(owner, visit.id, visit.starts, 1440));
    }

    @Test public void exclusiveSlotAllowsOnlyOneOfTwoSimultaneousPatients() throws Exception {
        enter();
        String secondaryStorage = storage + "_other";
        ClinicRepository second = new ClinicRepository(isolatedSession(secondaryStorage), db);
        second.register("Second Patient", SECOND, "", PASSWORD, PASSWORD);
        second.signIn(SECOND, PASSWORD);
        var chosen = times(FEATURED_OFFER, IN_PERSON).get(0);
        var start = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var firstAttempt = workers.submit(() -> reserveWhenReady(repo, start, chosen));
            var secondAttempt = workers.submit(() -> reserveWhenReady(second, start, chosen));
            start.countDown();
            boolean firstWon = firstAttempt.get(20, TimeUnit.SECONDS);
            boolean secondWon = secondAttempt.get(20, TimeUnit.SECONDS);
            assertTrue(firstWon ^ secondWon);
            assertEquals(1, repo.stats().upcoming() + second.stats().upcoming());
            assertTrue(db.clinic().reserved(chosen.id));
        } finally {
            workers.shutdownNow();
            application.deleteSharedPreferences(secondaryStorage);
        }
    }

    private boolean reserveWhenReady(ClinicRepository candidate, CountDownLatch start,
                                     Records.Slot slot) throws InterruptedException {
        start.await();
        try {
            candidate.book(slot.offeringId, slot.id, slot.mode, 0);
            return true;
        } catch (Invalid alreadyReserved) {
            assertTrue(alreadyReserved.getMessage().contains("no longer available"));
            return false;
        }
    }

    @Test public void booksPackageAndMovesElapsedVisitToCompletedHistory() {
        enter();
        var result = repo.search(search(PACKAGE, "Basic Wellness", "", "", "", 0), false).services().get(0);
        assertTrue(times(result.id, ONLINE).isEmpty());
        var known = times(result.id, IN_PERSON).get(0);
        var visit = repo.book(result.id, known.id, IN_PERSON, 0);
        long elapsed = millis(today().minusDays(2));
        db.getOpenHelper().getWritableDatabase().execSQL("UPDATE time_slots SET starts=?,ends=? WHERE id=?",
                new Object[]{elapsed, elapsed + 1_500_000L, known.id});
        assertEquals(visit.id, repo.visits(COMPLETED).get(0).id);
        assertEquals(0, repo.visits(CONFIRMED).size());
        assertEquals("Time elapsed · local status", repo.booking(visit.id).events().get(0).action);
        assertThrows(Invalid.class, () -> repo.cancel(visit.id));
        assertThrows(Invalid.class, () -> repo.book(result.id, known.id, IN_PERSON, 0));
    }
}
