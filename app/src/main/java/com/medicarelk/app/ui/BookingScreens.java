package com.medicarelk.app.ui;

import android.animation.ValueAnimator;
import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import com.medicarelk.app.R;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.data.Records.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.medicarelk.app.data.ClinicRepository.*;
import static com.medicarelk.app.domain.ClinicTime.*;

final class BookingScreens {
    private final ScreenFragment s;
    private final MainActivity n;
    private final Ui u;
    private final LinearLayout b;
    private final ClinicRepository r;
    private Result service;
    private Visit original;
    private String mode;
    private YearMonth month;
    private LocalDate day;
    private Slot selected;
    private SmartCalendar calendar;
    private LinearLayout slotsBox, modeBox;
    private MaterialButton review;
    private TextView summary;
    private Map<LocalDate, List<Slot>> days = new LinkedHashMap<>();

    BookingScreens(ScreenFragment screen) { s = screen; n = s.nav; u = s.ui; b = s.body(); r = s.repo; }

    void show(String screen) {
        switch (screen) {
            case MainActivity.BOOKINGS -> appointments();
            case "booking" -> details();
            case "customize" -> customize();
            case "review" -> review();
            case "success" -> success();
        }
    }

    private void step(int current) {
        LinearLayout steps = u.row();
        b.addView(steps);
        for (int i = 1; i <= 2; i++) {
            TextView item = u.text(i == 1 ? "1 · Customize" : "2 · Review", 13, i == current ? u.white : u.royal, true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(u.dp(8), u.dp(9), u.dp(8), u.dp(9));
            item.setBackground(u.shape(i == current ? u.royal : u.lavender, 13, 0));
            var p = new LinearLayout.LayoutParams(0, -2, 1);
            if (i == 2) p.setMarginStart(u.dp(7));
            steps.addView(item, p);
        }
        u.space(b, 13);
    }

    private void customize() {
        long replacement = s.frame.getLong("replace");
        u.top(replacement == 0 ? "EasyBook" : "Reschedule appointment");
        step(1);
        u.headline(b, "Customize your visit", "Choose a date and time in Sri Lanka time.");
        s.read(() -> {
            Result offer = r.offering(s.id());
            Visit previous = replacement == 0 ? null : r.booking(replacement).visit();
            return new Selection(offer, previous);
        }, info -> {
            service = info.service();
            original = info.original();
            mode = s.frame.getString("mode", original == null ? IN_PERSON : original.mode);
            if (!service.online) mode = IN_PERSON;
            try {
                month = YearMonth.parse(s.frame.getString("month", YearMonth.from(today()).toString()));
                if (month.isBefore(YearMonth.from(today()))) month = YearMonth.from(today());
            } catch (java.time.DateTimeException error) { month = YearMonth.from(today()); }
            String storedDay = s.frame.getString("day");
            day = storedDay == null ? null : LocalDate.parse(storedDay);
            LinearLayout provider = u.card(b, u.white, 15);
            serviceCard(provider, service);
            if (original != null) {
                u.space(provider, 10);
                u.label(provider, "Current booking · " + date(original.starts) + " at " + time(original.starts), 13, u.muted, false);
            }
            u.space(b, 15);
            if (service.online && DOCTOR.equals(service.kind)) {
                u.section(b, "Consultation type");
                modeBox = u.column();
                b.addView(modeBox);
                modes();
                u.space(b, 15);
            }
            u.section(b, "Smart Calendar");
            calendar = new SmartCalendar(s, b);
            u.space(b, 12);
            slotsBox = u.column();
            b.addView(slotsBox);
            LinearLayout sticky = s.binding.sticky;
            sticky.setVisibility(View.VISIBLE);
            summary = u.label(sticky, "", 14, u.ink, true);
            u.space(sticky, 6);
            review = u.button(sticky, "Review Booking", 0, this::openReview);
            updateSummary();
            loadMonth(false);
        });
    }

    private record Selection(Result service, Visit original) {}

    private void serviceCard(LinearLayout card, Result result) {
        LinearLayout row = u.row();
        card.addView(row);
        ImageViewBuilder.add(row, u, ExploreScreens.art(result.kind));
        LinearLayout labels = u.column();
        var p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(u.dp(12));
        row.addView(labels, p);
        u.label(labels, result.name, 17, u.ink, true);
        if (result.specialty != null) {
            u.space(labels, 4);
            u.label(labels, result.specialty, 13, u.royal, true);
        }
        u.space(labels, 4);
        u.label(labels, result.facility + " · " + result.city, 13, u.muted, false);
    }

    private static final class ImageViewBuilder {
        static void add(LinearLayout row, Ui u, int art) {
            var image = u.icon(art, 52);
            image.setBackground(u.shape(u.lavender, 13, 0));
            image.setClipToOutline(true);
            row.addView(image);
        }
    }

    private void modes() {
        modeBox.removeAllViews();
        for (String option : new String[]{IN_PERSON, ONLINE}) {
            LinearLayout card = u.card(modeBox, mode.equals(option) ? u.lavender : u.white, 5);
            u.menu(card, option.equals(IN_PERSON) ? R.drawable.ic_hospital : R.drawable.ic_video,
                    (mode.equals(option) ? "Selected · " : "") + option,
                    option.equals(IN_PERSON) ? "Visit the facility" : "Reserve a remote consultation time", () -> {
                        if (!mode.equals(option)) {
                            mode = option;
                            day = null;
                            selected = null;
                            s.frame.putString("mode", mode);
                            s.frame.remove("day");
                            s.frame.remove("slot");
                            modes();
                            loadMonth(true);
                        }
                    });
            if (option.equals(IN_PERSON)) u.space(modeBox, 6);
        }
    }

    private void loadMonth(boolean animate) {
        YearMonth requested = month;
        String requestedMode = mode;
        slotsBox.removeAllViews();
        u.progress(slotsBox);
        days.clear();
        selected = null;
        renderCalendar(animate);
        updateSummary();
        s.run(() -> r.month(service.id, requestedMode, requested), available -> {
            for (Slot slot : available) days.computeIfAbsent(at(slot.starts).toLocalDate(), date -> new ArrayList<>()).add(slot);
            if (day != null && !days.containsKey(day)) {
                day = null;
                s.frame.remove("day");
                s.frame.remove("slot");
            }
            if (day != null) {
                long previous = s.frame.getLong("slot");
                for (Slot slot : days.get(day)) if (slot.id == previous) selected = slot;
            }
            renderCalendar(false);
            renderSlots();
            updateSummary();
        }, message -> {
            slotsBox.removeAllViews();
            u.empty(slotsBox, R.drawable.ic_info, "Availability unavailable", message, "Try again", () -> loadMonth(false));
        });
    }

    private void renderCalendar(boolean animate) {
        calendar.render(month, day, days.keySet(), newMonth -> {
            month = newMonth;
            day = null;
            s.frame.putString("month", month.toString());
            s.frame.remove("day");
            s.frame.remove("slot");
            loadMonth(true);
        }, date -> {
            if (date.equals(day)) return;
            day = date;
            selected = null;
            s.frame.putString("day", date.toString());
            s.frame.remove("slot");
            renderCalendar(false);
            renderSlots();
            updateSummary();
        }, animate);
    }

    private void renderSlots() {
        slotsBox.removeAllViews();
        if (day == null) {
            if (days.isEmpty())
                u.empty(slotsBox, R.drawable.ic_clock, "No open times this month",
                        "Check another month or change the consultation type when available.", "", null);
            else u.label(slotsBox, "Select an available date to see appointment times.", 14, u.muted, false);
            return;
        }
        LinearLayout dateCard = u.card(slotsBox, u.lavender, 14);
        LinearLayout row = u.row();
        dateCard.addView(row);
        TextView tile = u.text(day.format(DateTimeFormatter.ofPattern("d\nMMM", Locale.ENGLISH)), 16, u.royal, true);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(u.shape(u.white, 14, 0));
        row.addView(tile, new LinearLayout.LayoutParams(u.dp(51), u.dp(54)));
        LinearLayout text = u.column();
        var p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(u.dp(12));
        row.addView(text, p);
        u.label(text, "Your selected date", 13, u.royal, true);
        u.space(text, 4);
        u.label(text, fullDate(day), 14, u.ink, true);
        row.addView(u.icon(R.drawable.ic_check, 23));
        u.space(slotsBox, 14);
        List<Slot> times = days.get(day);
        u.section(slotsBox, times.size() + (times.size() == 1 ? " available time" : " available times"));
        for (int group = 0; group < 3; group++) {
            LinearLayout chips = null;
            int column = 0;
            for (Slot slot : times) {
                int hour = at(slot.starts).getHour();
                if ((hour < 12 ? 0 : hour < 17 ? 1 : 2) != group) continue;
                if (chips == null) {
                    u.label(slotsBox, new String[]{"Morning", "Afternoon", "Evening"}[group], 14, u.muted, true);
                }
                if (chips == null || column == 2) {
                    chips = u.row();
                    slotsBox.addView(chips);
                    column = 0;
                }
                boolean chosen = selected != null && selected.id == slot.id;
                MaterialButton chip = u.button(time(slot.starts), chosen ? 0 : 1, () -> {
                    selected = slot;
                    s.frame.putLong("slot", slot.id);
                    renderSlots();
                    updateSummary();
                });
                chip.setCheckable(true);
                chip.setChecked(chosen);
                chip.setContentDescription(time(slot.starts) + (chosen ? ", selected" : ", available"));
                var params = new LinearLayout.LayoutParams(0, -2, 1);
                params.setMargins(0, u.dp(5), u.dp(6), u.dp(3));
                chips.addView(chip, params);
                column++;
            }
        }
    }

    private void updateSummary() {
        summary.setText(price(service.feeCents) + "  ·  " + (selected != null ? date(selected.starts) + " at " + time(selected.starts)
                : day == null ? "Choose an available date" : "Choose an available time"));
        review.setEnabled(selected != null);
    }

    private void openReview() {
        if (selected == null) return;
        Bundle frame = MainActivity.route("review", service.id, mode);
        frame.putLong("slot", selected.id);
        frame.putLong("starts", selected.starts);
        frame.putLong("replace", original == null ? 0 : original.id);
        n.open(frame);
    }

    private void review() {
        u.top("EasyBook");
        step(2);
        long replacement = s.frame.getLong("replace");
        u.headline(b, replacement == 0 ? "Review your booking" : "Review your new time", "Check your details before confirming.");
        s.read(() -> new Selection(r.offering(s.id()), replacement == 0 ? null : r.booking(replacement).visit()), selection -> {
            service = selection.service();
            original = selection.original();
            long starts = s.frame.getLong("starts");
            LinearLayout card = u.card(b, u.white, 16);
            serviceCard(card, service);
            u.space(card, 12);
            u.detail(card, "Patient", s.model.account.name());
            if (original != null) u.detail(card, "Current appointment", date(original.starts) + " · " + time(original.starts));
            u.detail(card, "Appointment date and time", date(starts) + " · " + time(starts));
            u.detail(card, "Consultation type", s.value());
            if (ONLINE.equals(s.value())) u.label(card, "This online reservation stays in the app. No video link is issued.", 13, u.muted, false);
            u.space(card, 8);
            u.detail(card, "Total fee", price(original == null ? service.feeCents : original.feeCents));
            u.space(b, 10);
            u.button(b, "Change Booking Details", 1, n::back);
            LinearLayout sticky = s.binding.sticky;
            sticky.setVisibility(View.VISIBLE);
            String title = replacement == 0 ? "Confirm Appointment" : "Confirm Reschedule";
            final MaterialButton button = u.button(sticky, title, 0, null);
            u.click(button, () -> {
                button.setEnabled(false);
                button.setText("Confirming…");
                s.run(() -> r.book(s.id(), s.frame.getLong("slot"), s.value(), replacement), visit -> {
                    Bundle frame = MainActivity.route("success", visit.id, replacement == 0 ? "" : "rescheduled");
                    n.reset(MainActivity.BOOKINGS);
                    n.open(frame);
                }, message -> {
                    button.setEnabled(true);
                    button.setText(title);
                    u.confirm("Could not confirm", message, "Stay here", "Choose another time", n::back);
                });
            });
        });
    }

    private void success() {
        u.top("EasyBook");
        s.read(() -> r.booking(s.id()).visit(), visit -> {
            LinearLayout banner = u.card(b, u.lavender, 18);
            View check = u.iconTile(R.drawable.ic_check, 61);
            banner.addView(check);
            u.space(banner, 11);
            u.label(banner, s.value().equals("rescheduled") ? "Your time is updated" : "You're all booked!", 28, u.ink, true);
            u.space(banner, 6);
            u.label(banner, "Your appointment is saved on this device.", 15, u.muted, false);
            if (s.motion()) {
                check.setScaleX(.4f);
                check.setScaleY(.4f);
                ValueAnimator grow = ValueAnimator.ofFloat(.4f, 1f);
                grow.setDuration(540);
                grow.addUpdateListener(value -> {
                    float size = (float) value.getAnimatedValue();
                    check.setScaleX(size);
                    check.setScaleY(size);
                });
                grow.start();
            }
            u.space(b, 13);
            visitInfo(u.card(b, u.white, 16), visit);
            u.space(b, 13);
            u.button(b, "View My Booking", 0, () -> n.replace(MainActivity.route("booking", visit.id, "")));
            u.space(b, 7);
            u.button(b, "Back to Home", 1, () -> n.reset(MainActivity.HOME));
        });
    }

    private void appointments() {
        u.top("MediCare LK", false, 0, "", null);
        u.headline(b, "My Bookings", "Manage your healthcare visits.");
        LinearLayout controls = u.column();
        b.addView(controls);
        LinearLayout items = u.column();
        b.addView(items);
        String chosen = s.frame.getString("status", CONFIRMED);
        renderAppointmentTabs(controls, items, chosen);
        readAppointments(items, chosen);
    }

    private void renderAppointmentTabs(LinearLayout controls, LinearLayout items, String chosen) {
        controls.removeAllViews();
        LinearLayout chips = u.row();
        controls.addView(chips);
        String[] states = {CONFIRMED, COMPLETED, CANCELLED};
        String[] names = {"Upcoming", "Completed", "Cancelled"};
        for (int i = 0; i < states.length; i++) {
            String status = states[i];
            MaterialButton button = u.button(names[i], status.equals(chosen) ? 0 : 1, () -> {
                if (status.equals(chosen)) return;
                s.frame.putString("status", status);
                renderAppointmentTabs(controls, items, status);
                readAppointments(items, status);
            });
            button.setMinHeight(u.dp(48));
            button.setMinimumHeight(u.dp(48));
            button.setPadding(u.dp(3), 0, u.dp(3), 0);
            button.setTextSize(13);
            button.setCheckable(true);
            button.setChecked(status.equals(chosen));
            var p = new LinearLayout.LayoutParams(0, -2, 1);
            if (i != 0) p.setMarginStart(u.dp(5));
            chips.addView(button, p);
        }
        u.space(controls, 14);
    }

    private void readAppointments(LinearLayout items, String status) {
        items.removeAllViews();
        u.progress(items);
        s.run(() -> r.visits(status), visits -> {
            items.removeAllViews();
            if (visits.isEmpty()) {
                String key = status.equals(CONFIRMED) ? "upcoming" : status.toLowerCase(Locale.ROOT);
                u.empty(items, R.drawable.ic_calendar, "No " + key + " appointments",
                        key.equals("upcoming") ? "Find an available doctor or service to book a visit." : "Your " + key + " visits will appear here.",
                        "Explore care", () -> n.tab(MainActivity.EXPLORE));
                return;
            }
            for (int i = 0; i < visits.size(); i++) {
                Visit visit = visits.get(i);
                if (i == 0 && status.equals(CONFIRMED)) {
                    highlight(s, items, visit, "View & Manage Booking");
                    if (visits.size() > 1) { u.space(items, 13); u.section(items, "Later appointments"); }
                } else {
                    compact(items, visit);
                    u.space(items, 8);
                }
            }
        }, message -> {
            items.removeAllViews();
            u.empty(items, R.drawable.ic_info, "Could not load", message, "Try again", () -> readAppointments(items, status));
        });
    }

    static void highlight(ScreenFragment screen, LinearLayout items, Visit visit, String action) {
        Ui u = screen.ui;
        LinearLayout hero = u.card(items, u.royal, 17);
        LinearLayout row = u.row();
        hero.addView(row);
        ImageViewBuilder.add(row, u, ExploreScreens.art(visit.kind));
        LinearLayout copy = u.column();
        var p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(u.dp(11));
        row.addView(copy, p);
        u.label(copy, visit.name, 19, u.white, true);
        u.space(copy, 4);
        u.label(copy, (visit.specialty == null ? "" : visit.specialty + " · ") + visit.facility, 13, u.fade, false);
        u.space(hero, 13);
        u.label(hero, date(visit.starts) + " · " + time(visit.starts), 15, u.white, true);
        u.space(hero, 5);
        u.label(hero, "Confirmed", 13, u.fade, true);
        u.space(hero, 12);
        MaterialButton button = u.button(hero, action, 1, () -> screen.nav.open("booking", visit.id));
        button.setBackgroundTintList(u.tint(u.white));
    }

    private void compact(LinearLayout items, Visit visit) {
        LinearLayout card = u.card(items, u.white, 12);
        LinearLayout row = u.row();
        card.addView(row);
        String label = at(visit.starts).format(DateTimeFormatter.ofPattern("d\nMMM", Locale.ENGLISH));
        TextView tile = u.text(label, 15, u.royal, true);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(u.shape(u.lavender, 10, 0));
        row.addView(tile, new LinearLayout.LayoutParams(u.dp(47), u.dp(51)));
        LinearLayout copy = u.column();
        var p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(u.dp(12));
        row.addView(copy, p);
        u.label(copy, visit.name, 16, u.ink, true);
        u.space(copy, 4);
        u.label(copy, visit.facility + " · " + time(visit.starts), 13, u.muted, false);
        u.space(copy, 3);
        u.label(copy, statusLabel(visit.status), 12, u.royal, true);
        row.addView(u.icon(R.drawable.ic_next, 23));
        var wrapper = (View) card.getParent();
        wrapper.setFocusable(true);
        u.click(wrapper, () -> n.open("booking", visit.id));
    }

    private void details() {
        u.top("Appointment details");
        s.read(() -> r.booking(s.id()), result -> {
            Visit visit = result.visit();
            u.headline(b, visit.name, visit.facility);
            LinearLayout card = u.card(b, u.white, 16);
            visitInfo(card, visit);
            if (!result.events().isEmpty()) {
                u.space(b, 14);
                u.section(b, "Booking history");
                LinearLayout events = u.card(b, u.white, 15);
                for (AppointmentEvent event : result.events()) {
                    u.detail(events, event.action, date(event.created) + " · " + time(event.created));
                }
            }
            if (COMPLETED.equals(visit.status)) {
                u.space(b, 11);
                u.label(b, "Completed means the scheduled time has passed in this local prototype.", 13, u.muted, false);
            }
            if (CONFIRMED.equals(visit.status) && visit.starts > now()) {
                u.space(b, 12);
                u.button(b, "Reschedule", 0, () -> {
                    Bundle next = MainActivity.route("customize", visit.offeringId, "");
                    next.putLong("replace", visit.id);
                    n.open(next);
                });
                u.space(b, 6);
                MaterialButton cancel = u.button(b, "Cancel Booking", 1, null);
                u.click(cancel, () -> u.confirm("Cancel this appointment?",
                        "The appointment will move to Cancelled and the reserved time will be released.",
                        "Keep Appointment", "Confirm Cancellation", () -> {
                            cancel.setEnabled(false);
                            s.run(() -> { r.cancel(visit.id); return null; }, value -> n.display(), message -> {
                                cancel.setEnabled(true);
                                u.message(message);
                            });
                        }));
            }
        });
    }

    private void visitInfo(LinearLayout card, Visit visit) {
        u.detail(card, "Booking reference", visit.reference);
        u.detail(card, "Patient", s.model.account.name());
        u.detail(card, "Service and facility", visit.name + "\n" + visit.facility);
        u.detail(card, "Date and time", date(visit.starts) + " · " + time(visit.starts));
        u.detail(card, "Consultation type", visit.mode);
        u.detail(card, "Fee", price(visit.feeCents));
        int tone = CANCELLED.equals(visit.status) ? u.muted : u.green;
        u.label(card, statusLabel(visit.status), 14, tone, true)
                .setContentDescription("Booking status, " + statusLabel(visit.status));
    }

    private static String statusLabel(String status) {
        return switch (status) {
            case CONFIRMED -> "Confirmed";
            case CANCELLED -> "Cancelled";
            default -> "Completed";
        };
    }
}
