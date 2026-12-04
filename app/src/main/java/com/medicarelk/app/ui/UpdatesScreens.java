package com.medicarelk.app.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.medicarelk.app.R;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.data.Records.Notice;
import com.medicarelk.app.data.Records.Visit;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.medicarelk.app.domain.ClinicTime.*;

final class UpdatesScreens {
    private final ScreenFragment s;
    private final MainActivity n;
    private final Ui u;
    private final LinearLayout b;
    private final ClinicRepository r;
    private SwipeRefreshLayout refresh;
    UpdatesScreens(ScreenFragment screen) { s = screen; n = s.nav; u = s.ui; b = s.body(); r = s.repo; }

    void show(String screen) {
        switch (screen) {
            case "notifications" -> notifications();
            case "notice" -> notice();
            case "tips" -> tips();
            case "tip" -> article();
            case "promotions" -> promotions();
            case "promotion" -> promotion();
        }
    }

    private void notifications() {
        u.top("Notifications", true, R.drawable.ic_settings, "Notification preferences", () -> n.open("notificationSettings"));
        u.headline(b, "Notifications", "Stay updated with your healthcare.");
        LinearLayout priority = u.column();
        b.addView(priority);
        LinearLayout control = u.column();
        b.addView(control);
        LinearLayout feed = u.column();
        b.addView(feed);
        var page = s.binding.page;
        page.removeView(s.binding.scroll);
        refresh = new SwipeRefreshLayout(n);
        refresh.setColorSchemeColors(u.royal);
        page.addView(refresh, new android.widget.FrameLayout.LayoutParams(-1, -1));
        refresh.addView(s.binding.scroll);
        refresh.setOnRefreshListener(() -> notificationFeed(priority, control, feed, s.frame.getString("filter", "")));
        notificationFeed(priority, control, feed, s.frame.getString("filter", ""));
    }

    private record Feed(List<Visit> active, List<Notice> notices) {}

    private void notificationFeed(LinearLayout priority, LinearLayout controls, LinearLayout feed, String filter) {
        controls.removeAllViews();
        List<String> options = java.util.Arrays.asList("All", "Bookings", "Health", "Offers");
        filters(controls, options, filter.isEmpty() ? "All" : filter, value -> {
            String category = value.equals("All") ? "" : value;
            s.frame.putString("filter", category);
            notificationFeed(priority, controls, feed, category);
        });
        u.button(controls, "Mark all as read", 2, () ->
                s.run(() -> { r.markAllRead(); return null; }, ignored -> notificationFeed(priority, controls, feed, filter), u::message));
        u.space(controls, 4);
        feed.removeAllViews();
        if (!refresh.isRefreshing()) u.progress(feed);
        s.run(() -> new Feed(r.visits(ClinicRepository.CONFIRMED), r.notices(filter)), result -> {
            refresh.setRefreshing(false);
            priority.removeAllViews();
            feed.removeAllViews();
            if (!result.active().isEmpty()) {
                Visit upcoming = result.active().get(0);
                LinearLayout card = u.card(priority, u.royal, 16);
                u.label(card, "Next appointment", 14, u.fade, true);
                u.space(card, 7);
                u.label(card, upcoming.name, 20, u.white, true);
                u.space(card, 5);
                u.label(card, date(upcoming.starts) + " · " + time(upcoming.starts), 14, u.white, false);
                u.space(card, 11);
                var action = u.button(card, "View Appointment", 1, () -> n.open("booking", upcoming.id));
                action.setBackgroundTintList(u.tint(u.white));
                u.space(priority, 13);
            }
            if (result.notices().isEmpty()) {
                u.empty(feed, R.drawable.ic_bell, "No notifications", "Updates for this category will appear here.", "", null);
                return;
            }
            String section = "";
            for (Notice notice : result.notices()) {
                LocalDate date = at(notice.created).toLocalDate();
                String group = date.equals(today()) ? "Today" : date.equals(today().minusDays(1)) ? "Yesterday" : "Earlier";
                if (!section.equals(group)) {
                    if (!section.isEmpty()) u.space(feed, 6);
                    u.section(feed, group);
                    section = group;
                }
                LinearLayout item = u.card(feed, notice.seen ? u.white : u.lavender, 7);
                u.menu(item, icon(notice.category), (notice.seen ? "" : "●  ") + notice.title,
                        notice.message + "\n" + time(notice.created), () -> n.open("notice", notice.id));
                u.space(feed, 7);
            }
        }, message -> {
            refresh.setRefreshing(false);
            feed.removeAllViews();
            u.empty(feed, R.drawable.ic_info, "Could not load", message, "Try again",
                    () -> notificationFeed(priority, controls, feed, filter));
        });
    }

    private static int icon(String category) {
        return switch (category) {
            case "Bookings" -> R.drawable.ic_calendar;
            case "Offers" -> R.drawable.ic_spark;
            default -> R.drawable.ic_heart;
        };
    }

    private void notice() {
        u.top("Notification details");
        s.read(() -> r.openNotice(s.id()), notice -> {
            b.addView(u.iconTile(icon(notice.category), 52));
            u.space(b, 13);
            u.headline(b, notice.title, date(notice.created) + " · " + time(notice.created));
            u.label(u.card(b, u.white, 16), notice.message, 16, u.ink, false);
            u.space(b, 14);
            if (notice.appointmentId != null)
                u.button(b, "View Appointment", 0, () -> n.open("booking", notice.appointmentId));
            else if (notice.articleId != null)
                u.button(b, notice.promotion ? "View Offer" : "Read Health Tip", 0, () ->
                        n.open(notice.promotion ? "promotion" : "tip", notice.articleId));
        });
    }

    private void tips() {
        u.top("Health tips");
        u.headline(b, "Everyday wellbeing", "Browse general health and wellness information.");
        LinearLayout controls = u.column();
        b.addView(controls);
        LinearLayout items = u.column();
        b.addView(items);
        s.read(r::tipCategories, categories -> {
            List<String> all = new ArrayList<>();
            all.add("All");
            all.addAll(categories);
            loadTips(controls, items, all, s.frame.getString("category", "All"));
        });
    }

    private void loadTips(LinearLayout controls, LinearLayout items, List<String> categories, String value) {
        controls.removeAllViews();
        filters(controls, categories, value, selected -> {
            s.frame.putString("category", selected);
            loadTips(controls, items, categories, selected);
        });
        u.space(controls, 9);
        items.removeAllViews();
        u.progress(items);
        s.run(() -> r.tips(value.equals("All") ? "" : value), tips -> {
            items.removeAllViews();
            for (var tip : tips) contentCard(items, tip.title, tip.category, tip.preview, R.drawable.art_wellness, () -> n.open("tip", tip.id));
        }, message -> {
            items.removeAllViews();
            u.empty(items, R.drawable.ic_info, "Could not load", message, "Try again", () -> loadTips(controls, items, categories, value));
        });
    }

    private void filters(LinearLayout parent, List<String> items, String chosen, java.util.function.Consumer<String> select) {
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(n);
        scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout row = u.row();
        scroller.addView(row);
        parent.addView(scroller);
        for (String label : items) {
            var button = u.button(label, label.equals(chosen) ? 0 : 1, () -> { if (!label.equals(chosen)) select.accept(label); });
            button.setMinimumHeight(u.dp(48));
            button.setMinHeight(u.dp(48));
            button.setPadding(u.dp(10), 0, u.dp(10), 0);
            button.setTextSize(13);
            button.setCheckable(true);
            button.setChecked(label.equals(chosen));
            var p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginEnd(u.dp(5));
            row.addView(button, p);
        }
        View selected = row.getChildAt(items.indexOf(chosen));
        if (selected != null) scroller.post(() -> scroller.scrollTo(Math.max(0, selected.getLeft() - u.dp(16)), 0));
    }

    private void contentCard(LinearLayout parent, String title, String category, String subtitle, int artwork, Runnable open) {
        LinearLayout card = u.card(parent, u.white, 12);
        LinearLayout row = u.row();
        card.addView(row);
        var art = u.icon(artwork, 63);
        art.setBackground(u.shape(u.lavender, 12, 0));
        art.setClipToOutline(true);
        row.addView(art);
        LinearLayout copy = u.column();
        var lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginStart(u.dp(11));
        row.addView(copy, lp);
        u.label(copy, category, 12, u.royal, true);
        u.space(copy, 3);
        u.label(copy, title, 16, u.ink, true);
        u.space(copy, 4);
        u.label(copy, subtitle, 13, u.muted, false);
        row.addView(u.icon(R.drawable.ic_next, 19));
        View tap = (View) card.getParent();
        tap.setFocusable(true);
        u.click(tap, open);
        u.space(parent, 8);
    }

    private void article() {
        u.top("Health tip");
        s.read(() -> r.tip(s.id()), tip -> {
            if (tip == null) { u.empty(b, R.drawable.ic_info, "Health tip unavailable", "", "Back", n::back); return; }
            if ("Nutrition".equals(tip.category)) nutritionArtwork();
            else new ExploreScreens(s).artwork(b, R.drawable.art_wellness);
            u.space(b, 13);
            u.headline(b, tip.title, tip.category);
            u.label(u.card(b, u.white, 17), tip.body, 16, u.ink, false);
            if (tip.source != null) {
                u.space(b, 12);
                u.button(b, "Read the WHO source", 1, () -> {
                    try { n.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(tip.source))); }
                    catch (ActivityNotFoundException error) { u.message("A web browser is needed to open this source."); }
                });
            }
        });
    }

    private void nutritionArtwork() {
        LinearLayout card = u.card(b, u.lavender, 0);
        android.widget.ImageView photo = new android.widget.ImageView(n);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        photo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        card.addView(photo, new LinearLayout.LayoutParams(-1, u.dp(157)));
        String url = "https://upload.wikimedia.org/wikipedia/commons/thumb/0/09/Fruit_and_vegetables_basket.jpg/500px-Fruit_and_vegetables_basket.jpg";
        var request = com.bumptech.glide.Glide.with(s).load(url)
                .override(u.dp(350), u.dp(157)).centerCrop()
                .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.RESOURCE)
                .placeholder(R.drawable.art_wellness).error(R.drawable.art_wellness);
        if (s.motion()) request = request.transition(com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade(210));
        request.into(photo);
        u.space(b, 5);
        u.label(b, "Fruit and vegetables photo · National Cancer Institute, public domain", 11, u.muted, false);
    }
    private void promotions() {
        u.top("Health promotions");
        u.headline(b, "Wellness offers", "Explore fictional offers and example health packages.");
        s.read(r::promotions, offers -> {
            for (var promotion : offers)
                contentCard(b, promotion.title, "Sample offer", promotion.preview, R.drawable.art_package, () -> n.open("promotion", promotion.id));
        });
    }

    private void promotion() {
        u.top("Promotion details");
        s.read(() -> r.promotion(s.id()), promotion -> {
            if (promotion == null) { u.empty(b, R.drawable.ic_info, "Promotion unavailable", "", "Back", n::back); return; }
            new ExploreScreens(s).artwork(b, R.drawable.art_package);
            u.space(b, 13);
            u.headline(b, promotion.title, "Sample offer");
            u.label(u.card(b, u.white, 17), promotion.body, 16, u.ink, false);
            if (promotion.offeringId != null) {
                u.space(b, 12);
                u.button(b, "View Health Package", 0, () -> n.open("service", promotion.offeringId));
            }
        });
    }
}
