package com.medicarelk.app.ui;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.medicarelk.app.R;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.data.ClinicRepository.Account;
import com.medicarelk.app.data.ClinicRepository.Note;
import com.medicarelk.app.domain.Inputs;
import java.io.File;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static com.medicarelk.app.domain.ClinicTime.*;

final class PatientScreens {
    private static final int PLAIN = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private static final int EMAIL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
    private static final int PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final List<String> NOTE_TYPES = Arrays.asList("Existing condition", "Known allergy", "Medication", "Other note");
    private final ScreenFragment s;
    private final MainActivity n;
    private final Ui u;
    private final LinearLayout b;
    private final ClinicRepository r;

    PatientScreens(ScreenFragment screen) { s = screen; n = s.nav; u = s.ui; b = s.body(); r = s.repo; }

    void show(String screen) {
        switch (screen) {
            case MainActivity.PROFILE -> profile();
            case "personal" -> personal();
            case "medical" -> medical();
            case "note" -> medicalNote();
            case "settings" -> settings();
            case "notificationSettings" -> preferences();
            case "privacy" -> privacy();
            case "password" -> changePassword();
            case "delete" -> deleteAccount();
            case "about" -> about();
            case "help" -> new SupportScreens(s).help();
            case "faq" -> new SupportScreens(s).faq();
            case "support" -> new SupportScreens(s).form();
            case "requests" -> new SupportScreens(s).requests();
        }
    }

    private void profile() {
        u.top("MediCare LK", false, R.drawable.ic_settings, "Settings", () -> n.open("settings"));
        u.headline(b, "My Profile", "");
        Account account = s.model.account;
        LinearLayout identity = u.card(b, u.royal, 16);
        LinearLayout row = u.row();
        identity.addView(row);
        addPhoto(row, account, 58);
        LinearLayout copy = u.column();
        var params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginStart(u.dp(12));
        row.addView(copy, params);
        u.label(copy, account.name(), 20, u.white, true);
        u.space(copy, 4);
        u.label(copy, "Patient " + String.format(java.util.Locale.ENGLISH, "P-%06d", account.id()), 13, u.fade, true);
        u.space(copy, 4);
        u.label(copy, account.email() == null ? account.phone() : account.email(), 13, u.white, false);
        row.addView(u.iconButton(R.drawable.ic_edit, "Edit profile", () -> n.open("personal")));
        u.space(identity, 13);
        LinearLayout summary = u.row();
        identity.addView(summary);
        View progress = u.progress(identity);
        s.run(r::stats, stats -> {
            identity.removeView(progress);
            number(summary, stats.total(), "Total");
            number(summary, stats.upcoming(), "Upcoming");
            number(summary, stats.completed(), "Completed");
        }, message -> { identity.removeView(progress); u.label(identity, message, 13, u.white, false); });
        u.space(b, 18);
        u.section(b, "My Health");
        LinearLayout first = u.row(), second = u.row();
        b.addView(first);
        ExploreScreens.tile(s, first, R.drawable.ic_person, "Personal Details", "Identity and contact", () -> n.open("personal"));
        gap(first);
        ExploreScreens.tile(s, first, R.drawable.ic_heart, "Medical History", "Your private notes", () -> n.open("medical"));
        u.space(b, 8);
        b.addView(second);
        ExploreScreens.tile(s, second, R.drawable.ic_calendar, "My Bookings", "Visits and history", () -> n.tab(MainActivity.BOOKINGS));
        gap(second);
        ExploreScreens.tile(s, second, R.drawable.ic_bell, "Notifications", "Updates and reminders", () -> n.open("notifications"));
        u.space(b, 17);
        u.section(b, "More");
        LinearLayout items = u.card(b, u.white, 5);
        u.menu(items, R.drawable.ic_shield, "Privacy & Security", "", () -> n.open("privacy"));
        u.menu(items, R.drawable.ic_help, "Help & Support", "", () -> n.open("help"));
        u.menu(items, R.drawable.ic_info, "About MediCare LK", "", () -> n.open("about"));
        u.space(b, 11);
        u.button(b, "Log Out", 1, this::logout);
    }

    private void gap(LinearLayout row) { row.addView(new View(n), new LinearLayout.LayoutParams(u.dp(8), 1)); }

    private void number(LinearLayout row, int count, String label) {
        LinearLayout item = u.column();
        item.setGravity(Gravity.CENTER);
        row.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
        u.label(item, String.valueOf(count), 22, u.white, true).setGravity(Gravity.CENTER);
        u.space(item, 4);
        u.label(item, label, 12, u.fade, false).setGravity(Gravity.CENTER);
    }

    private void addPhoto(LinearLayout row, Account account, int size) {
        var image = u.icon(R.drawable.ic_person, size);
        image.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        image.setBackground(u.shape(u.lavender, size / 2, 0));
        image.setClipToOutline(true);
        row.addView(image);
        if (account.photo() != null) {
            image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            var request = Glide.with(s).load(new File(account.photo())).override(u.dp(size), u.dp(size))
                    .placeholder(R.drawable.art_doctor).error(R.drawable.ic_person)
                    .diskCacheStrategy(DiskCacheStrategy.NONE).skipMemoryCache(true).circleCrop();
            if (s.motion()) request = request.transition(DrawableTransitionOptions.withCrossFade(200));
            request.into(image);
        }
    }

    private void personal() {
        u.top("Personal Details");
        u.headline(b, "Edit your profile", "Keep your name and contact details up to date.");
        Account account = s.model.account;
        LinearLayout avatar = u.card(b, u.white, 13);
        LinearLayout row = u.row();
        avatar.addView(row);
        addPhoto(row, account, 57);
        row.addView(u.button("Change profile photo", 2, this::photoChoices), new LinearLayout.LayoutParams(0, -2, 1));
        u.space(b, 13);
        Ui.Field name = profileField("Full name", PLAIN, "name", account.name());
        Ui.Field email = profileField("Email address", EMAIL, "email", Ui.safe(account.email()));
        Ui.Field phone = profileField("Sri Lankan phone number", InputType.TYPE_CLASS_PHONE, "phone", Ui.safe(account.phone()));
        String[] birth = {s.frame.getString("birth", Ui.safe(account.birthDate()))};
        MaterialButton date = u.button(b, birth[0].isEmpty() ? "Choose date of birth" : "Date of birth · " + birth[0], 1, null);
        u.click(date, () -> {
            LocalDate start = birth[0].isEmpty() ? today().minusYears(25) : LocalDate.parse(birth[0]);
            DatePickerDialog picker = new DatePickerDialog(n, (view, year, month, day) -> {
                birth[0] = LocalDate.of(year, month + 1, day).toString();
                s.frame.putString("birth", birth[0]);
                date.setText("Date of birth · " + birth[0]);
            }, start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.getDatePicker().setMinDate(millis(LocalDate.of(1900, 1, 1)));
            picker.show();
        });
        u.button(b, "Clear date of birth", 2, () -> {
            birth[0] = "";
            s.frame.putString("birth", "");
            date.setText("Choose date of birth");
        });
        MaterialButton save = u.button(b, "Save Personal Details", 0, null);
        u.click(save, () -> {
            if (name.value().trim().isEmpty()) { name.error("Enter your full name."); return; }
            try { Inputs.email(email.value()); } catch (Inputs.Invalid invalid) { email.error(invalid.getMessage()); return; }
            try { Inputs.phone(phone.value()); } catch (Inputs.Invalid invalid) { phone.error(invalid.getMessage()); return; }
            if (email.value().trim().isEmpty() && phone.value().trim().isEmpty()) {
                email.error("Enter an email address or phone number.");
                return;
            }
            save.setEnabled(false);
            String nameText = name.value(), emailText = email.value(), phoneText = phone.value(), birthday = birth[0];
            s.run(() -> r.updateProfile(nameText, emailText, phoneText, birthday), updated -> {
                s.model.account = updated;
                n.back();
            }, message -> {
                save.setEnabled(true);
                if (message.contains("email")) email.error(message);
                else if (message.contains("phone")) phone.error(message);
                else u.message(message);
            });
        });
    }

    private Ui.Field profileField(String label, int type, String key, String initial) {
        Ui.Field field = u.field(b, label, type, s.frame.getString(key, initial));
        u.onText(field.edit(), value -> s.frame.putString(key, value));
        return field;
    }

    private void photoChoices() {
        BottomSheetDialog dialog = new BottomSheetDialog(n);
        LinearLayout sheet = u.column();
        sheet.setPadding(u.dp(19), u.dp(17), u.dp(19), u.dp(22));
        u.headline(sheet, "Profile photo", "Choose a picture from your device.");
        u.button(sheet, "Pick from device", 0, () -> { dialog.dismiss(); s.pickPhoto(); });
        if (s.model.account.photo() != null) {
            u.space(sheet, 8);
            u.button(sheet, "Remove photo", 1, () -> {
                dialog.dismiss();
                s.run(() -> r.updatePhoto(null), result -> { s.model.account = result; n.display(); }, u::message);
            });
        }
        dialog.setContentView(sheet);
        dialog.show();
    }

    private void medical() {
        u.top("Medical History", true, R.drawable.ic_plus, "Add medical note", () -> n.open("note"));
        u.headline(b, "Medical history", "Your self-reported conditions, allergies and other health notes.");
        s.read(r::notes, notes -> {
            if (notes.isEmpty()) {
                u.empty(b, R.drawable.ic_heart, "No medical notes", "You can keep optional notes about your health here.",
                        "Add medical note", () -> n.open("note"));
            } else {
                for (Note note : notes) {
                    String preview = note.body().length() > 100 ? note.body().substring(0, 97) + "…" : note.body();
                    u.menu(u.card(b, u.white, 5), R.drawable.ic_heart, note.category(), preview, () -> n.open("note", note.id()));
                    u.space(b, 8);
                }
            }
        });
    }

    private void medicalNote() {
        u.top(s.id() == 0 ? "Add medical note" : "Medical note");
        u.headline(b, s.id() == 0 ? "Add a health note" : "Edit your health note",
                "This is patient-entered information for your own reference.");
        if (s.id() == 0) noteForm(null);
        else s.read(r::notes, all -> {
            for (Note note : all) if (note.id() == s.id()) { noteForm(note); return; }
            u.empty(b, R.drawable.ic_info, "Medical note unavailable", "", "Back", n::back);
        });
    }

    private void noteForm(Note original) {
        Spinner category = u.select(b, "Category", NOTE_TYPES, original == null ? NOTE_TYPES.get(0) : original.category());
        Ui.Field body = u.field(b, "Medical note", PLAIN | InputType.TYPE_TEXT_FLAG_MULTI_LINE, original == null ? "" : original.body());
        MaterialButton save = u.button(b, "Save Medical Note", 0, null);
        u.click(save, () -> {
            if (body.value().trim().isEmpty()) { body.error("Enter a medical note."); return; }
            String entry = body.value(), type = Ui.chosen(category);
            save.setEnabled(false);
            s.run(() -> { r.saveNote(s.id(), type, entry); return null; }, ignored -> n.back(), message -> {
                save.setEnabled(true);
                body.error(message);
            });
        });
        if (original != null) {
            u.space(b, 8);
            u.button(b, "Delete Medical Note", 1, () -> u.confirm("Delete this medical note?",
                    "This removes the note from your account on this device.", "Keep note", "Delete", () ->
                            s.run(() -> { r.deleteNote(s.id()); return null; }, ignored -> n.back(), u::message)));
        }
    }

    private void settings() {
        u.top("Settings");
        u.headline(b, "Settings", "Manage notifications, feedback and account preferences.");
        LinearLayout menu = u.card(b, u.white, 5);
        u.menu(menu, R.drawable.ic_bell, "Notifications & reminders", "Appointment alerts, health updates and offers", () -> n.open("notificationSettings"));
        u.menu(menu, R.drawable.ic_shield, "Privacy & Security", "Account settings and data choices", () -> n.open("privacy"));
        u.menu(menu, R.drawable.ic_info, "About MediCare LK", "Version 1.2", () -> n.open("about"));
        s.read(r::settings, settings -> {
            u.space(b, 15);
            u.section(b, "Accessibility & feedback");
            LinearLayout card = u.card(b, u.white, 12);
            MaterialSwitch haptics = toggle(card, "Haptic feedback", settings.haptics());
            MaterialSwitch reducedMotion = toggle(card, "Reduced motion", settings.reducedMotion());
            u.space(card, 8);
            u.button(card, "Save Accessibility Preferences", 0, () -> save(new ClinicRepository.Settings(
                    settings.reminders(), settings.dayBefore(), settings.hourBefore(), settings.health(), settings.offers(),
                    haptics.isChecked(), reducedMotion.isChecked())));
            u.space(b, 12);
            u.button(b, "Log Out", 1, this::logout);
        });
    }

    private void preferences() {
        u.top("Notification preferences");
        u.headline(b, "Notifications & reminders", "Choose which alerts you want to receive.");
        s.read(r::settings, settings -> {
            LinearLayout card = u.card(b, u.white, 12);
            var reminders = toggle(card, "Appointment reminders", settings.reminders());
            var day = toggle(card, "About 24 hours before", settings.dayBefore());
            var hour = toggle(card, "About 1 hour before", settings.hourBefore());
            day.setEnabled(reminders.isChecked());
            hour.setEnabled(reminders.isChecked());
            reminders.setOnCheckedChangeListener((button, checked) -> { day.setEnabled(checked); hour.setEnabled(checked); });
            u.space(card, 5);
            toggleHeading(card, "Health & offers");
            var health = toggle(card, "Health and awareness tips", settings.health());
            var offers = toggle(card, "Wellness promotions", settings.offers());
            u.space(card, 8);
            u.button(card, "Save Notification Preferences", 0, () -> save(new ClinicRepository.Settings(reminders.isChecked(),
                    day.isChecked(), hour.isChecked(), health.isChecked(), offers.isChecked(), settings.haptics(), settings.reducedMotion())));
            u.space(b, 13);
            boolean enabled = n.getSystemService(NotificationManager.class).areNotificationsEnabled();
            u.label(b, enabled ? "Android notifications are enabled. Delivery times are approximate."
                    : "Android notifications are disabled. Your in-app notifications remain available.", 14, u.muted, false);
            u.space(b, 7);
            u.button(b, "Manage Android notifications", 1, () -> {
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(n, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED && !s.frame.getBoolean("asked")) {
                    s.frame.putBoolean("asked", true);
                    s.requestAlerts();
                } else n.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, n.getPackageName()));
            });
        });
    }

    private void toggleHeading(LinearLayout card, String title) { u.label(card, title, 15, u.ink, true); }

    private void save(ClinicRepository.Settings settings) {
        s.run(() -> { r.saveSettings(settings); return settings; }, value -> {
            s.model.apply(value);
            u.message("Preferences saved.");
        }, u::message);
    }

    private MaterialSwitch toggle(LinearLayout parent, String label, boolean checked) {
        MaterialSwitch item = new MaterialSwitch(n);
        item.setText(label);
        item.setTextColor(u.ink);
        item.setTextSize(15);
        item.setMinHeight(u.dp(50));
        item.setShowText(false);
        item.setChecked(checked);
        parent.addView(item, new LinearLayout.LayoutParams(-1, -2));
        return item;
    }

    private void privacy() {
        u.top("Privacy & Security");
        u.headline(b, "Your privacy", "Manage your account and the information saved on this device.");
        LinearLayout summary = u.card(b, u.white, 16);
        u.detail(summary, "Local storage", "Accounts, appointments and support requests are stored in the app on this device.");
        u.detail(summary, "Medical notes", "Notes are encrypted with an Android Keystore key. They are visible to your signed-in account.");
        u.detail(summary, "Reminders", "System alerts use general text and open only for the booking’s patient account.");
        u.detail(summary, "Account deletion", "Deleting your account removes your profile, notes, bookings, notifications and support requests. Future times are released.");
        u.space(b, 12);
        LinearLayout list = u.card(b, u.white, 5);
        u.menu(list, R.drawable.ic_shield, "Change password", "Create a new password and recovery code", () -> n.open("password"));
        u.menu(list, R.drawable.ic_close, "Delete account", "Remove your local account data", () -> n.open("delete"));
    }

    private void changePassword() {
        u.top("Change password");
        u.headline(b, "Change your password", "You’ll receive a new recovery code and sign in again.");
        Ui.Field current = u.field(b, "Current password", PASS, "");
        Ui.Field replacement = u.field(b, "New password", PASS, "");
        Ui.Field confirm = u.field(b, "Confirm new password", PASS, "");
        MaterialButton save = u.button(b, "Change Password", 0, null);
        u.click(save, () -> {
            if (current.value().isEmpty()) { current.error("Enter your current password."); return; }
            if (!AuthScreens.passwordFields(replacement, confirm)) return;
            String old = current.value(), password = replacement.value(), repeat = confirm.value();
            save.setEnabled(false);
            s.run(() -> r.changePassword(old, password, repeat), code -> {
                s.model.account = null;
                s.model.recovery = code;
                n.reset(MainActivity.LOGIN);
                n.open(MainActivity.RECOVERY, 0, "Password updated");
            }, message -> { save.setEnabled(true); current.error(message); });
        });
    }

    private void deleteAccount() {
        u.top("Delete account");
        u.headline(b, "Delete your account?", "This permanently removes your data from MediCare LK on this device.");
        Ui.Field password = u.field(b, "Current password", PASS, "");
        MaterialButton delete = u.button(b, "Delete Account", 0, null);
        u.click(delete, () -> {
            if (password.value().isEmpty()) { password.error("Enter your current password."); return; }
            String secret = password.value();
            u.confirm("Permanently delete account?", "Your upcoming bookings will be released, and your local account history will be deleted.",
                    "Keep account", "Delete permanently", () -> {
                        delete.setEnabled(false);
                        s.run(() -> { r.deleteAccount(secret); return null; }, ignored -> endSession(), message -> {
                            delete.setEnabled(true);
                            password.error(message);
                        });
                    });
        });
    }

    private void about() {
        u.top("About MediCare LK");
        b.addView(u.icon(R.drawable.medicare_wordmark, 136));
        u.space(b, 14);
        u.headline(b, "MediCare LK", n.getString(R.string.app_tagline));
        LinearLayout card = u.card(b, u.white, 16);
        u.detail(card, "Version", "1.2");
        u.detail(card, "Purpose", "An academic prototype for appointment booking in Sri Lanka.");
        u.detail(card, "Sample healthcare data", "All provider profiles, facilities, fees, offers and appointment times are fictional.");
        u.detail(card, "Online appointments", "Online reservations are saved on this device. The app does not provide video calls.");
        u.detail(card, "Support", "Support requests are stored locally on this device.");
    }

    private void logout() {
        u.confirm("Log out of MediCare LK?", "You can sign in again to access your account and bookings.",
                "Stay signed in", "Log Out", () -> s.run(() -> { r.logout(); return null; }, ignored -> endSession(), u::message));
    }

    private void endSession() {
        s.model.account = null;
        s.model.apply(null);
        n.reset(MainActivity.LOGIN);
    }
}
