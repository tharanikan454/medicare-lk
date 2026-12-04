package com.medicarelk.app.ui;

import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Spinner;
import com.google.android.material.button.MaterialButton;
import com.medicarelk.app.R;
import com.medicarelk.app.data.Records.Faq;
import java.util.Arrays;

import static com.medicarelk.app.domain.ClinicTime.*;

final class SupportScreens {
    private final ScreenFragment s;
    private final MainActivity n;
    private final Ui u;
    private final LinearLayout b;

    SupportScreens(ScreenFragment screen) { s = screen; n = s.nav; u = s.ui; b = s.body(); }

    void help() {
        u.top("Help & Support");
        u.headline(b, "How can we help?", "Find answers about your account and appointments.");
        LinearLayout links = u.card(b, u.white, 5);
        u.menu(links, R.drawable.ic_help, "Frequently Asked Questions", "Find answers by topic", () -> n.open("faq"));
        u.menu(links, R.drawable.ic_edit, "Customer Support", "Save a support request on this device", () -> n.open("support"));
        u.menu(links, R.drawable.ic_package, "Submitted requests", "View your saved requests", () -> n.open("requests"));
    }

    void faq() {
        u.top("FAQ");
        u.headline(b, "Frequently asked questions", "Search account, booking and notification topics.");
        Ui.Field field = u.field(b, "Search FAQs", InputType.TYPE_CLASS_TEXT, s.frame.getString("faqQuery", ""));
        LinearLayout feed = u.column();
        b.addView(feed);
        Handler throttle = new Handler(Looper.getMainLooper());
        Runnable query = () -> { if (s.binding != null) search(feed, s.frame.getString("faqQuery", "")); };
        u.onText(field.edit(), value -> {
            s.frame.putString("faqQuery", value);
            throttle.removeCallbacks(query);
            throttle.postDelayed(query, 170);
        });
        query.run();
    }

    private void search(LinearLayout feed, String value) {
        feed.removeAllViews();
        u.progress(feed);
        s.run(() -> s.repo.faqs(value), rows -> {
            feed.removeAllViews();
            if (rows.isEmpty()) u.empty(feed, R.drawable.ic_search, "No matching questions", "Try searching another topic.", "", null);
            String category = "";
            for (Faq faq : rows) {
                if (!category.equals(faq.category)) {
                    if (!category.isEmpty()) u.space(feed, 5);
                    u.section(feed, faq.category);
                    category = faq.category;
                }
                LinearLayout card = u.card(feed, u.white, 5);
                var answer = u.label(card, faq.answer, 14, u.muted, false);
                card.removeView(answer);
                answer.setPadding(u.dp(12), u.dp(7), u.dp(12), u.dp(13));
                answer.setVisibility(View.GONE);
                u.menu(card, R.drawable.ic_help, faq.question, "", () -> {
                    if (s.motion()) TransitionManager.beginDelayedTransition(card, new AutoTransition().setDuration(160));
                    answer.setVisibility(answer.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
                });
                card.addView(answer);
                u.space(feed, 6);
            }
        }, message -> {
            feed.removeAllViews();
            u.empty(feed, R.drawable.ic_info, "Could not load FAQs", message, "Try again", () -> search(feed, value));
        });
    }

    void form() {
        u.top("Customer Support");
        u.headline(b, "Write a support request", "Requests are saved on this device.");
        Ui.Field subject = u.field(b, "Subject", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, "");
        Spinner category = u.select(b, "Category", Arrays.asList("Bookings", "Account", "Notifications", "Other"), "Bookings");
        Ui.Field message = u.field(b, "Message", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, "");
        MaterialButton submit = u.button(b, "Submit Request", 0, null);
        u.click(submit, () -> {
            if (subject.value().trim().isEmpty()) { subject.error("Enter a subject."); return; }
            if (message.value().trim().isEmpty()) { message.error("Enter your message."); return; }
            String title = subject.value(), body = message.value(), topic = Ui.chosen(category);
            submit.setEnabled(false);
            s.run(() -> s.repo.support(title, topic, body), reference -> {
                String text = "Your request was saved on this device. Reference " + reference + ".";
                s.frame.putString("reference", text);
                n.replace(MainActivity.route("requests", 0, text));
            }, error -> { submit.setEnabled(true); message.error(error); });
        });
        u.space(b, 7);
        u.button(b, "View Submitted Requests", 2, () -> n.open("requests"));
    }

    void requests() {
        u.top("Submitted requests");
        u.headline(b, "Your support requests", s.value().isEmpty() ? "Requests saved on this device." : s.value());
        s.read(s.repo::requests, requests -> {
            if (requests.isEmpty()) {
                u.empty(b, R.drawable.ic_help, "No saved requests", "You can save a new support request at any time.",
                        "New request", () -> n.open("support"));
            } else for (var row : requests) {
                LinearLayout card = u.card(b, u.white, 15);
                u.label(card, row.subject, 17, u.ink, true);
                u.space(card, 5);
                u.label(card, row.category + " · " + row.reference + " · " + date(row.created), 13, u.royal, true);
                u.space(card, 8);
                u.label(card, row.message, 15, u.muted, false);
                u.space(b, 8);
            }
        });
    }
}
