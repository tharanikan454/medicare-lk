package com.medicarelk.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.medicarelk.app.R;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.databinding.ItemCatalogBinding;
import com.medicarelk.app.domain.Inputs;

import java.util.ArrayList;
import java.util.List;

import static com.medicarelk.app.data.ClinicRepository.*;
import static com.medicarelk.app.data.Records.*;
import static com.medicarelk.app.domain.ClinicTime.*;

final class ExploreScreens {
    private static final String FACILITY = "facility";
    private final ScreenFragment s;
    private final MainActivity n;
    private final Ui u;
    private final LinearLayout b;
    private final ClinicRepository r;
    private CatalogAdapter adapter;
    private TextView results;
    private LinearLayout hint;

    ExploreScreens(ScreenFragment screen) { s = screen; n = s.nav; u = s.ui; b = s.body(); r = s.repo; }

    void show(String screen) {
        switch (screen) {
            case MainActivity.HOME -> home();
            case MainActivity.EXPLORE -> explore();
            case "catalog" -> catalog();
            case "service" -> service();
            case "facility" -> facility();
        }
    }

    private void home() {
        u.top("MediCare LK", false, R.drawable.ic_bell, "Notifications", () -> n.open("notifications"));
        String first = s.model.account.name().trim().split("\\s+", 2)[0];
        u.headline(b, "Hello, " + first, "How can we help you today?");
        searchEntry(b);
        u.space(b, 14);
        LinearLayout hero = u.card(b, u.royal, 17);
        LinearLayout inner = u.row();
        hero.addView(inner);
        LinearLayout copy = u.column();
        inner.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        u.label(copy, "Better care,\ncloser to you.", 25, u.white, true);
        u.space(copy, 7);
        u.label(copy, "Find a care provider and choose a time that suits you.", 13, u.white, false);
        u.space(copy, 13);
        var button = u.button("Find a Doctor", 1, () -> n.open("catalog", 0, DOCTOR));
        button.setBackgroundTintList(u.tint(u.white));
        copy.addView(button, new LinearLayout.LayoutParams(-2, u.dp(48)));
        var art = (androidx.constraintlayout.motion.widget.MotionLayout) LayoutInflater.from(n).inflate(R.layout.view_hero_art, inner, false);
        inner.addView(art);
        if (s.motion()) art.post(art::transitionToEnd);
        else art.setProgress(1f);
        u.space(b, 19);
        LinearLayout featured = u.column();
        b.addView(featured);
        u.section(b, "Healthcare services");
        shortcuts(b);
        u.space(b, 20);
        u.section(b, "Your next appointment");
        LinearLayout upcoming = u.column();
        b.addView(upcoming);
        var progress = new LoadingCard(u);
        upcoming.addView(progress, new LinearLayout.LayoutParams(-1, u.dp(94)));
        s.run(() -> new HomeData(r.visits(CONFIRMED), r.unread(),
                r.search(search(DOCTOR, "", "", "", 0, "", 0, Integer.MAX_VALUE, 0), false).services(),
                r.tips(""), r.promotions()), data -> {
            upcoming.removeView(progress);
            var bar = s.binding.topBar;
            View bell = bar.getChildAt(bar.getChildCount() - 1);
            bell.setContentDescription("Notifications" + (data.unread == 0 ? "" : ", " + data.unread + " unread"));
            if (data.unread > 0) {
                bar.removeView(bell);
                android.widget.FrameLayout bellBox = new android.widget.FrameLayout(n);
                bellBox.addView(bell, new android.widget.FrameLayout.LayoutParams(u.dp(48), u.dp(48)));
                TextView badge = u.text(data.unread > 99 ? "99+" : String.valueOf(data.unread), 10, u.white, true);
                badge.setGravity(Gravity.CENTER);
                badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                badge.setMinWidth(u.dp(17));
                badge.setPadding(u.dp(3), 0, u.dp(3), 0);
                badge.setBackground(u.shape(u.royal, 9, u.white));
                var badgeParams = new android.widget.FrameLayout.LayoutParams(-2, u.dp(17), Gravity.TOP | Gravity.END);
                bellBox.addView(badge, badgeParams);
                bar.addView(bellBox);
                if (s.motion()) {
                    android.animation.ObjectAnimator swing = android.animation.ObjectAnimator.ofFloat(bell, View.ROTATION, 0f, -7f, 6f, 0f);
                    swing.setDuration(245);
                    swing.start();
                }
            }
            if (data.visits.isEmpty()) {
                u.empty(upcoming, R.drawable.ic_calendar, "No upcoming visits",
                        "Your next confirmed appointment will appear here.", "Find Healthcare Services", () -> n.tab(MainActivity.EXPLORE));
            } else BookingScreens.highlight(s, upcoming, data.visits.get(0), "View booking");
            if (!data.doctors.isEmpty()) {
                u.section(featured, "Featured doctor", "See all", () -> n.open("catalog", 0, DOCTOR));
                insertCard(featured, serviceCard(data.doctors.get(0)));
                u.space(featured, 7);
            }
            u.space(b, 16);
            u.section(b, "Health tips", "See all", () -> n.open("tips"));
            if (!data.tips.isEmpty()) {
                var tip = data.tips.get(0);
                u.menu(u.card(b, u.white, 5), R.drawable.ic_heart, tip.title, tip.preview, () -> n.open("tip", tip.id));
            }
            u.space(b, 12);
            u.section(b, "Wellness offers", "See all", () -> n.open("promotions"));
            if (!data.offers.isEmpty()) {
                var offer = data.offers.get(0);
                u.menu(u.card(b, u.white, 5), R.drawable.ic_spark, offer.title, "Sample offer", () -> n.open("promotion", offer.id));
            }
            u.space(b, 14);
            sampleDataNote(b);
        }, message -> {
            upcoming.removeView(progress);
            u.empty(upcoming, R.drawable.ic_info, "Could not load", message, "Try again", n::display);
        });
    }

    private record HomeData(List<Visit> visits, int unread, List<Result> doctors, List<Tip> tips, List<Promotion> offers) {}

    private void explore() {
        u.top("MediCare LK", false, 0, "", null);
        u.headline(b, "Explore care", "Browse consultations, diagnostics and check-ups.");
        searchEntry(b);
        u.space(b, 17);
        u.section(b, "Healthcare services");
        shortcuts(b);
        u.space(b, 22);
        u.section(b, "Health and wellness");
        LinearLayout card = u.card(b, u.white, 6);
        u.menu(card, R.drawable.ic_heart, "Health tips", "Everyday wellbeing and awareness", () -> n.open("tips"));
        u.menu(card, R.drawable.ic_spark, "Wellness offers", "Browse check-up offers", () -> n.open("promotions"));
        u.space(b, 17);
        sampleDataNote(b);
    }

    private void searchEntry(LinearLayout parent) {
        LinearLayout outer = u.card(parent, u.white, 6);
        LinearLayout row = u.row();
        outer.addView(row);
        row.addView(u.iconButton(R.drawable.ic_search, "Search", () -> n.open("catalog")));
        TextView entry = u.text("Search doctors, hospitals, services...", 14, u.muted, false);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setMinHeight(u.dp(48));
        var params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginStart(u.dp(9));
        row.addView(entry, params);
        u.click(entry, () -> n.open("catalog"));
        entry.setFocusable(true);
        row.addView(u.iconButton(R.drawable.ic_sliders, "Open search filters", () -> {
            Bundle frame = MainActivity.route("catalog", 0, "");
            frame.putBoolean("openFilters", true);
            n.open(frame);
        }));
    }

    private void shortcuts(LinearLayout parent) {
        LinearLayout first = u.row(), second = u.row();
        parent.addView(first);
        tile(first, R.drawable.ic_doctor, "Find Doctors", "Consultations", () -> n.open("catalog", 0, DOCTOR));
        gap(first);
        tile(first, R.drawable.ic_hospital, "Hospitals & Clinics", "Find a facility", () -> n.open("catalog", 0, FACILITY));
        u.space(parent, 9);
        parent.addView(second);
        tile(second, R.drawable.ic_lab, "Lab Tests", "Browse diagnostics", () -> n.open("catalog", 0, LAB));
        gap(second);
        tile(second, R.drawable.ic_package, "Health Packages", "Book a check-up", () -> n.open("catalog", 0, PACKAGE));
    }

    private void gap(LinearLayout row) { row.addView(new View(n), new LinearLayout.LayoutParams(u.dp(9), 1)); }

    static void tile(ScreenFragment s, LinearLayout row, int icon, String title, String detail, Runnable action) {
        Ui u = s.ui;
        LinearLayout wrapper = u.column();
        row.addView(wrapper, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout card = u.card(wrapper, u.white, 12);
        card.addView(u.iconTile(icon, 40));
        u.space(card, 8);
        u.label(card, title, 15, u.ink, true);
        u.space(card, 4);
        u.label(card, detail, 12, u.muted, false);
        View cardView = (View) card.getParent();
        cardView.setFocusable(true);
        u.click(cardView, action);
    }

    private void tile(LinearLayout row, int icon, String title, String detail, Runnable action) {
        tile(s, row, icon, title, detail, action);
    }

    private void catalog() {
        u.top(switch (s.value()) {
            case DOCTOR -> "Find Doctors";
            case FACILITY -> "Hospitals & Clinics";
            case LAB -> "Lab Tests";
            case PACKAGE -> "Health Packages";
            default -> "Search & Filter";
        }, true, R.drawable.ic_sliders, "Filters", this::filters);

        LinearLayout header = u.column();
        header.setPadding(u.dp(20), u.dp(5), u.dp(20), u.dp(4));
        ViewGroup shell = (ViewGroup) s.binding.getRoot();
        shell.addView(header, 1, new LinearLayout.LayoutParams(-1, -2));
        Ui.Field query = u.field(header, "Search by name or location", InputType.TYPE_CLASS_TEXT, s.frame.getString("query", ""));
        query.edit().setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        results = u.label(header, "Searching…", 13, u.muted, false);
        u.space(header, 4);
        hint = u.column();
        header.addView(hint);
        adapter = new CatalogAdapter();
        s.binding.scroll.setVisibility(View.GONE);
        s.binding.list.setVisibility(View.VISIBLE);
        s.binding.list.setLayoutManager(new LinearLayoutManager(n));
        s.binding.list.setAdapter(adapter);
        Runnable load = this::loadResults;
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        u.onText(query.edit(), value -> {
            s.frame.putString("query", value);
            handler.removeCallbacks(load);
            handler.postDelayed(load, 200);
        });
        query.edit().setOnEditorActionListener((view, which, event) -> {
            if (which != EditorInfo.IME_ACTION_SEARCH) return false;
            n.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(view.getWindowToken(), 0);
            handler.removeCallbacks(load);
            load.run();
            return true;
        });
        if (s.frame.getBoolean("openFilters")) {
            s.frame.remove("openFilters");
            filters();
        } else loadResults();
    }

    private void loadResults() {
        if (s.binding == null) return;
        results.setText("Searching…");
        hint.removeAllViews();
        Search filters = currentSearch();
        boolean facilities = FACILITY.equals(filters.kind()) || (filters.kind().isEmpty() && filters.mode().isEmpty()
                && filters.specialty().isEmpty() && filters.horizon() == 0 && filters.min() == 0 && filters.max() == Integer.MAX_VALUE);
        s.run(() -> r.search(filters, facilities), found -> {
            List<CatalogAdapter.Card> cards = new ArrayList<>();
            for (Facility facility : found.facilities()) cards.add(facilityCard(facility));
            for (Result service : found.services()) cards.add(serviceCard(service, filters.mode()));
            results.setText(cards.size() + (cards.size() == 1 ? " result" : " results") + filterBanner(filters));
            adapter.submitList(cards);
            if (cards.isEmpty()) u.empty(hint, R.drawable.ic_search, "No matching results",
                    "Try a different search or change your filters.", "Clear filters", () -> { clearFilters(); loadResults(); });
        }, error -> {
            results.setText("Search unavailable");
            u.empty(hint, R.drawable.ic_info, "Could not load", error, "Try again", this::loadResults);
        });
    }

    private Search currentSearch() {
        return search(s.value(), s.frame.getString("query", ""), s.frame.getString("city", ""),
                s.frame.getString("specialty", ""), 0, s.frame.getString("mode", ""),
                s.frame.getInt("min", 0), s.frame.getInt("max", Integer.MAX_VALUE), s.frame.getInt("horizon", 0));
    }

    private String filterBanner(Search search) {
        ArrayList<String> filters = new ArrayList<>();
        if (!search.city().isEmpty()) filters.add(search.city());
        if (!search.specialty().isEmpty()) filters.add(search.specialty());
        if (!search.mode().isEmpty()) filters.add(search.mode());
        if (search.horizon() != 0) filters.add(search.horizon() == 1 ? "Available today" : "Within 7 days");
        if (search.min() > 0 || search.max() < Integer.MAX_VALUE) filters.add("Fee range");
        return filters.isEmpty() ? " · Fictional services" : " · " + String.join(" · ", filters);
    }

    private static Search search(String kind, String query, String city, String specialty, long facility,
                                 String mode, int min, int max, int horizon) {
        return new Search(kind, query, city, specialty, facility, mode, min, max, horizon);
    }

    private void clearFilters() {
        for (String key : new String[]{"city", "specialty", "mode", "horizon", "min", "max"}) s.frame.remove(key);
    }

    private void filters() {
        s.run(() -> java.util.Arrays.asList(r.cities(), r.specialties()), options -> {
            loadResults();
            Search saved = currentSearch();
            BottomSheetDialog dialog = new BottomSheetDialog(n);
            androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(n);
            LinearLayout form = u.column();
            form.setPadding(u.dp(20), u.dp(18), u.dp(20), u.dp(20));
            scroll.addView(form);
            u.headline(form, "Search filters", "Refine results by location and availability.");
            Spinner cities = u.select(form, "Location", withAny("All locations", options.get(0)), saved.city());
            boolean physician = saved.kind().isEmpty() || saved.kind().equals(DOCTOR);
            boolean service = !saved.kind().equals(FACILITY);
            Spinner specialty = physician ? u.select(form, "Specialization", withAny("All specializations", options.get(1)), saved.specialty()) : null;
            Spinner mode = physician ? u.select(form, "Consultation type", java.util.Arrays.asList("All consultation types", IN_PERSON, ONLINE), saved.mode()) : null;
            Spinner horizon = service ? u.select(form, "Availability", java.util.Arrays.asList("Any date", "Available today", "Within 7 days"),
                    saved.horizon() == 1 ? "Available today" : saved.horizon() == 7 ? "Within 7 days" : "Any date") : null;
            Ui.Field low = service ? u.field(form, "Minimum fee (LKR)", InputType.TYPE_CLASS_NUMBER, saved.min() == 0 ? "" : "" + saved.min() / 100) : null;
            Ui.Field high = service ? u.field(form, "Maximum fee (LKR)", InputType.TYPE_CLASS_NUMBER,
                    saved.max() == Integer.MAX_VALUE ? "" : "" + saved.max() / 100) : null;
            u.button(form, "Apply Filters", 0, () -> {
                int min = fee(low, 0), max = fee(high, Integer.MAX_VALUE);
                if (min == -1 || max == -1) return;
                if (max < min) { high.error("The maximum fee must be at least the minimum."); return; }
                clearFilters();
                s.frame.putString("city", selected(cities));
                s.frame.putString("specialty", selected(specialty));
                s.frame.putString("mode", selected(mode));
                s.frame.putInt("horizon", horizon == null || horizon.getSelectedItemPosition() == 0 ? 0
                        : horizon.getSelectedItemPosition() == 1 ? 1 : 7);
                s.frame.putInt("min", min);
                s.frame.putInt("max", max);
                dialog.dismiss();
                loadResults();
            });
            u.space(form, 8);
            u.button(form, "Clear Filters", 2, () -> { clearFilters(); dialog.dismiss(); loadResults(); });
            dialog.setContentView(scroll);
            dialog.show();
        }, u::message);
    }

    private static String selected(Spinner spinner) { return spinner == null || spinner.getSelectedItemPosition() == 0 ? "" : Ui.chosen(spinner); }
    static List<String> withAny(String first, List<String> rest) {
        List<String> items = new ArrayList<>();
        items.add(first);
        items.addAll(rest);
        return items;
    }

    private static int fee(Ui.Field field, int fallback) {
        if (field == null || field.value().isEmpty()) return fallback;
        try {
            int rupees = Integer.parseInt(field.value());
            if (rupees >= 0 && rupees <= 1_000_000) return rupees * 100;
        } catch (NumberFormatException ignored) {}
        field.error("Enter a fee between 0 and 1,000,000 LKR.");
        return -1;
    }

    private CatalogAdapter.Card facilityCard(Facility facility) {
        Runnable open = () -> n.open("facility", facility.id);
        return new CatalogAdapter.Card("f" + facility.id, facility.name, facility.kind + " · " + facility.city,
                facility.address, facility.hours, "", R.drawable.art_facility, "View details", open, open);
    }

    private CatalogAdapter.Card serviceCard(Result row) { return serviceCard(row, ""); }

    private CatalogAdapter.Card serviceCard(Result row, String mode) {
        Runnable open = () -> n.open("service", row.id);
        Runnable book = () -> {
            Bundle selection = MainActivity.route("customize", row.id, "");
            if (!mode.isEmpty()) selection.putString("mode", mode);
            n.open(selection);
        };
        String title = row.specialty == null ? row.description
                : row.catalogRank == 1 ? row.qualifications + " · " + row.specialty : row.specialty;
        String next = row.next == null ? "No open slots" : "Next " + at(row.next).toLocalDate().format(
                java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) + " · " + time(row.next);
        return new CatalogAdapter.Card("s" + row.id, row.name, title,
                row.facility + " · " + row.city + "\n" + price(row.feeCents), next, badge(row),
                art(row.kind), row.next == null ? "View details" : "Book now", open, row.next == null ? open : book);
    }

    private void insertCard(LinearLayout parent, CatalogAdapter.Card card) {
        var binding = ItemCatalogBinding.inflate(LayoutInflater.from(n), parent, false);
        parent.addView(binding.getRoot());
        CatalogAdapter.bind(binding, card);
    }

    private void service() {
        u.top("Service details");
        s.read(() -> {
            Result service = r.offering(s.id());
            return new ServiceInfo(service, r.alternatives(service.serviceId), PACKAGE.equals(service.kind) ? r.included(service.serviceId) : java.util.Collections.emptyList());
        }, info -> {
            Result row = info.result();
            artwork(b, art(row.kind));
            u.space(b, 14);
            u.headline(b, row.name, row.specialty == null ? kindName(row.kind) : row.specialty);
            if (row.catalogRank == 1) {
                TextView badge = u.label(u.card(b, u.lavender, 12), badge(row), 14, u.royal, true);
                androidx.core.view.ViewCompat.setAccessibilityHeading(badge, true);
                u.space(b, 10);
            }
            LinearLayout item = u.card(b, u.white, 16);
            u.detail(item, "Location", row.facility + " · " + row.city + "\n" + row.address);
            u.detail(item, "Fee", price(row.feeCents));
            u.detail(item, "Next available", row.next == null ? "No open slots" : date(row.next) + " · " + time(row.next));
            if (DOCTOR.equals(row.kind)) {
                u.detail(item, "Consultation types", row.online ? "In-person and online" : "In-person");
                u.detail(item, "Illustrative experience", row.qualifications + " · " + row.years + " years");
            }
            u.detail(item, "About", row.description);
            if (row.preparation != null) u.detail(item, "Preparation", row.preparation);
            if (!info.tests().isEmpty()) u.detail(item, "Included tests", String.join("\n", info.tests()));
            if (info.alternatives().size() > 1) {
                u.space(b, 16);
                u.section(b, "Other facilities");
                for (Result other : info.alternatives()) {
                    if (other.id != row.id) {
                        u.menu(u.card(b, u.white, 3), R.drawable.ic_hospital, other.facility,
                                other.city + " · " + price(other.feeCents), () -> n.open("service", other.id));
                        u.space(b, 7);
                    }
                }
            }
            u.space(b, 12);
            sampleDataNote(b);
            sticky(row.kind.equals(LAB) ? "Book Test" : row.kind.equals(PACKAGE) ? "Book Package" : "Book Appointment",
                    row.next != null && (!DOCTOR.equals(row.kind) || row.catalogRank > 0), () -> n.open("customize", s.id()));
        });
    }

    private String badge(Result row) {
        return row.catalogRank == 1 ? n.getString(R.string.featured_doctor_badge) : "";
    }

    private record ServiceInfo(Result result, List<Result> alternatives, List<String> tests) {}

    private void facility() {
        u.top("Facility details");
        s.read(() -> new FacilityInfo(r.facility(s.id()),
                r.search(search("", "", "", "", s.id(), "", 0, Integer.MAX_VALUE, 0), false).services()), info -> {
            Facility location = info.location();
            artwork(b, R.drawable.art_facility);
            u.space(b, 13);
            u.headline(b, location.name, location.kind + " · " + location.city);
            LinearLayout card = u.card(b, u.white, 16);
            u.detail(card, "Address", location.address);
            u.detail(card, "Opening hours", location.hours);
            u.detail(card, "About", location.description);
            for (String kind : new String[]{DOCTOR, LAB, PACKAGE}) {
                List<Result> group = info.services().stream().filter(row -> row.kind.equals(kind)).collect(java.util.stream.Collectors.toList());
                if (group.isEmpty()) continue;
                u.space(b, 16);
                u.section(b, kindName(kind));
                for (Result result : group) insertCard(b, serviceCard(result));
            }
            sampleDataNote(b);
        });
    }

    private record FacilityInfo(Facility location, List<Result> services) {}

    void artwork(LinearLayout parent, int art) {
        LinearLayout card = u.card(parent, u.lavender, 5);
        card.setGravity(Gravity.CENTER);
        ImageView image = u.icon(art, 128);
        card.addView(image);
    }

    void sticky(String label, boolean enabled, Runnable action) {
        LinearLayout sticky = s.binding.sticky;
        sticky.setVisibility(View.VISIBLE);
        u.button(sticky, label, 0, action).setEnabled(enabled);
    }

    private void sampleDataNote(LinearLayout parent) {
        u.label(parent, "Provider profiles, fees and availability are sample data.", 13, u.muted, false);
    }

    static String kindName(String kind) {
        return switch (kind) {
            case DOCTOR -> "Doctors";
            case LAB -> "Lab Tests";
            default -> "Health Packages";
        };
    }

    static int art(String kind) {
        return switch (kind) {
            case DOCTOR -> R.drawable.art_doctor;
            case LAB -> R.drawable.art_lab;
            default -> R.drawable.art_package;
        };
    }
}
