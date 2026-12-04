package com.medicarelk.app.ui;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import com.medicarelk.app.R;
import com.medicarelk.app.databinding.ViewCalendarBinding;
import com.medicarelk.app.domain.ClinicTime;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

final class SmartCalendar {
    private static final DateTimeFormatter TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private final Ui u;
    private final ViewCalendarBinding b;

    SmartCalendar(ScreenFragment screen, LinearLayout parent) {
        u = screen.ui;
        b = ViewCalendarBinding.inflate(LayoutInflater.from(screen.nav), parent, false);
        parent.addView(b.getRoot());
    }

    void render(YearMonth month, LocalDate selected, Set<LocalDate> available,
                Consumer<YearMonth> changeMonth, Consumer<LocalDate> select, boolean animate) {
        b.monthBar.removeAllViews();
        b.days.removeAllViews();
        LocalDate today = ClinicTime.today();
        View previous = u.iconButton(R.drawable.ic_back, "Previous month", () -> changeMonth.accept(month.minusMonths(1)));
        previous.setEnabled(month.isAfter(YearMonth.from(today)));
        previous.setAlpha(previous.isEnabled() ? 1 : .38f);
        b.monthBar.addView(previous);
        TextView heading = u.text(month.format(TITLE), 19, u.ink, true);
        heading.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(heading, true);
        b.monthBar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        View next = u.iconButton(R.drawable.ic_next, "Next month", () -> changeMonth.accept(month.plusMonths(1)));
        next.setEnabled(month.isBefore(YearMonth.from(today.plusDays(ClinicTime.WINDOW_DAYS - 1))));
        next.setAlpha(next.isEnabled() ? 1 : .38f);
        b.monthBar.addView(next);
        u.space(b.days, 8);
        LinearLayout labels = u.row();
        b.days.addView(labels);
        for (String weekday : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}) {
            TextView label = u.text(weekday, 11, u.muted, true);
            label.setGravity(Gravity.CENTER);
            labels.addView(label, new LinearLayout.LayoutParams(0, u.dp(29), 1));
        }
        LocalDate cursor = ClinicTime.gridStart(month);
        do {
            LinearLayout week = u.row();
            b.days.addView(week);
            for (int i = 0; i < 7; i++, cursor = cursor.plusDays(1)) {
                LocalDate date = cursor;
                if (!YearMonth.from(date).equals(month)) {
                    week.addView(new View(u.c), new LinearLayout.LayoutParams(0, u.dp(48), 1));
                    continue;
                }
                boolean open = available.contains(date) && !date.isBefore(today);
                boolean current = open && date.equals(selected);
                LinearLayout day = u.column();
                day.setGravity(Gravity.CENTER);
                day.setPadding(0, u.dp(3), 0, u.dp(3));
                day.setMinimumHeight(u.dp(48));
                var p = new LinearLayout.LayoutParams(0, -1, 1);
                p.setMargins(u.dp(1), u.dp(2), u.dp(1), 0);
                week.addView(day, p);
                day.setBackground(u.shape(current ? u.royal : open ? u.lavender : u.white, 11, 0));
                TextView num = u.text(String.valueOf(date.getDayOfMonth()), 14, current ? u.white : open ? u.ink : u.muted, current);
                num.setGravity(Gravity.CENTER);
                num.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                day.addView(num, new LinearLayout.LayoutParams(-1, -2));
                View dot = new View(u.c);
                dot.setBackground(u.shape(current ? u.white : u.green, 4, 0));
                var dotParams = new LinearLayout.LayoutParams(u.dp(5), u.dp(5));
                dotParams.topMargin = u.dp(4);
                day.addView(dot, dotParams);
                if (!open) dot.setVisibility(View.INVISIBLE);
                day.setContentDescription(ClinicTime.fullDate(date) + (current ? ", selected and available" : open ? ", available" : ", unavailable"));
                day.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                day.setSelected(current);
                day.setEnabled(open);
                if (open) {
                    day.setFocusable(true);
                    u.click(day, () -> select.accept(date));
                }
            }
        } while (!cursor.isAfter(month.atEndOfMonth()));
        if (animate && u.s.motion()) {
            b.days.setAlpha(.3f);
            b.days.animate().alpha(1).setDuration(190).start();
        }
    }
}
