package com.medicarelk.app.ui;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.medicarelk.app.MediCareApp;
import com.medicarelk.app.R;
import com.medicarelk.app.domain.ClinicTime;
import java.time.YearMonth;
import java.util.UUID;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.CoreMatchers.allOf;
import static org.hamcrest.CoreMatchers.not;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class EasyBookUiTest {
    private static final String PASSWORD = "ScreenDemo2026";

    @Test public void registerSignInBookViaCalendarAndCancelAcrossRecreation() throws Exception {
        MediCareApp app = ApplicationProvider.getApplicationContext();
        var repository = app.repository();
        repository.logout();
        String email = "ui-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
        try (ActivityScenario<MainActivity> screen = ActivityScenario.launch(MainActivity.class)) {
            await(withText("Welcome back"));
            tap(button("Create Account"));
            fill("Full name", "Screen Patient");
            fill("Email address", email);
            fill("Password", PASSWORD);
            fill("Confirm password", PASSWORD);
            closeSoftKeyboard();
            tap(button("Create Account"));
            await(withText("Account created"));
            tap(button("Continue to Sign In"));
            fill("Email address or phone number", email);
            fill("Password", PASSWORD);
            closeSoftKeyboard();
            tap(button("Sign In"));
            await(withText("Hello, Screen"));
            await(withText("Featured doctor"));
            await(withText("Sri Lanka’s Top Specialist"));
            await(withText("Dr. Abishalini Tharanikan"));
            assertSelectedTab(R.id.tab_home);
            tap(withId(R.id.tab_explore));
            await(withText("Explore care"));
            assertSelectedTab(R.id.tab_explore);
            screen.recreate();
            await(withText("Explore care"));
            assertSelectedTab(R.id.tab_explore);
            tap(withId(R.id.tab_bookings));
            await(withText("My Bookings"));
            assertSelectedTab(R.id.tab_bookings);
            tap(withId(R.id.tab_profile));
            await(withText("My Profile"));
            assertSelectedTab(R.id.tab_profile);
            tap(withId(R.id.tab_home));
            await(withText("Hello, Screen"));
            assertSelectedTab(R.id.tab_home);
            tap(button("Find a Doctor"));
            onView(withId(R.id.tab_home)).check(matches(not(isDisplayed())));
            fill("Search by name or location", "Abishalini Tharanikan");
            closeSoftKeyboard();
            Matcher<View> provider = withText("Kilinochchi Hospital · Kilinochchi\nLKR 1,000");
            await(provider);
            tap(provider);
            await(button("Book Appointment"));
            tap(button("Book Appointment"));
            await(withText("Smart Calendar"));
            var month = YearMonth.from(ClinicTime.today());
            var slots = reminderEligibleSlots(repository, month);
            if (slots.isEmpty()) {
                tap(withContentDescription("Next month"));
                month = month.plusMonths(1);
                slots = reminderEligibleSlots(repository, month);
            }
            assertFalse(slots.isEmpty());
            var first = slots.get(0);
            String day = ClinicTime.date(first.starts);
            Matcher<View> availableDay = withContentDescription(day + ", available");
            await(availableDay);
            tap(availableDay);
            await(withText("Your selected date"));
            tap(button(ClinicTime.time(first.starts)));
            screen.recreate();
            await(withContentDescription(day + ", selected and available"));
            tap(button("Review Booking"));
            await(withText("Review your booking"));
            tap(button("Confirm Appointment"));
            await(withText("You're all booked!"));
            var saved = repository.visits(com.medicarelk.app.data.ClinicRepository.CONFIRMED).get(0);
            String reminderTag = "appointment:" + repository.restore().id() + ":" + saved.id;
            androidx.work.WorkManager work = androidx.work.WorkManager.getInstance(app);
            awaitReminderWork(work, reminderTag, 2);
            screen.recreate();
            await(withText("You're all booked!"));
            tap(button("View My Booking"));
            await(button("Cancel Booking"));
            tap(button("Cancel Booking"));
            tap(button("Confirm Cancellation"));
            await(withContentDescription("Booking status, Cancelled"));
            assertEquals(1, repository.visits(com.medicarelk.app.data.ClinicRepository.CANCELLED).size());
            awaitReminderWork(work, reminderTag, 0);
        } finally {
            if (repository.restore() != null) repository.deleteAccount(PASSWORD);
        }
    }

    private static java.util.List<com.medicarelk.app.data.Records.Slot> reminderEligibleSlots(
            com.medicarelk.app.data.ClinicRepository repository, YearMonth month) {
        return repository.month(3116, ClinicTime.IN_PERSON, month).stream()
                .filter(slot -> slot.starts > ClinicTime.now() + java.util.concurrent.TimeUnit.DAYS.toMillis(2))
                .collect(java.util.stream.Collectors.toList());
    }

    private static void awaitReminderWork(androidx.work.WorkManager work, String tag, int expected) throws Exception {
        long end = SystemClock.uptimeMillis() + 5000;
        long actual;
        do {
            actual = work.getWorkInfosByTag(tag).get(5, java.util.concurrent.TimeUnit.SECONDS).stream()
                    .filter(entry -> !entry.getState().isFinished()).count();
            if (actual == expected) return;
            SystemClock.sleep(75);
        } while (SystemClock.uptimeMillis() < end);
        assertEquals(expected, actual);
    }
    private static void assertSelectedTab(int id) {
        onView(withId(id)).check(matches(allOf(isSelected(), isCompletelyDisplayed())));
    }

    private static void fill(String label, String value) {
        Matcher<View> field = allOf(isAssignableFrom(EditText.class), withHint(label));
        await(field);
        onView(field).perform(reveal(), replaceText(value));
    }

    private static Matcher<View> button(String label) {
        return allOf(isAssignableFrom(Button.class), withText(label));
    }

    private static void tap(Matcher<View> matcher) { onView(matcher).perform(reveal(), click()); }

    private static void await(Matcher<View> matcher) {
        long until = SystemClock.uptimeMillis() + 12_000;
        AssertionError last = null;
        while (SystemClock.uptimeMillis() < until) {
            try {
                onView(matcher).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
                return;
            } catch (NoMatchingViewException ignored) {
                SystemClock.sleep(80);
            } catch (AssertionError error) {
                last = error;
                SystemClock.sleep(80);
            }
        }
        if (last != null) throw last;
        fail("View unavailable: " + matcher);
    }

    private static ViewAction reveal() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return withEffectiveVisibility(Visibility.VISIBLE); }
            @Override public String getDescription() { return "scroll the target into view"; }
            @Override public void perform(UiController controller, View view) {
                View item = view;
                while (item.getParent() instanceof View parent
                        && !(parent instanceof androidx.recyclerview.widget.RecyclerView)) item = parent;
                if (item.getParent() instanceof androidx.recyclerview.widget.RecyclerView list) {
                    int position = list.getChildAdapterPosition(item);
                    if (position != androidx.recyclerview.widget.RecyclerView.NO_POSITION
                            && list.getLayoutManager() instanceof androidx.recyclerview.widget.LinearLayoutManager manager) {
                        manager.scrollToPositionWithOffset(position, 0);
                        controller.loopMainThreadForAtLeast(240);
                    }
                }
                view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), true);
                controller.loopMainThreadForAtLeast(160);
            }
        };
    }
}
