package com.medicarelk.app.ui;

import android.animation.ObjectAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.PersistableBundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import com.medicarelk.app.R;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.domain.Inputs;

import static com.medicarelk.app.ui.MainActivity.*;

final class AuthScreens {
    private static final int NORMAL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
    private static final int EMAIL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
    private static final int PASSWORD = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private final ScreenFragment s;
    private final MainActivity nav;
    private final Ui u;
    private final LinearLayout body;

    AuthScreens(ScreenFragment s) {
        this.s = s;
        nav = s.nav;
        u = s.ui;
        body = s.body();
    }

    void show(String screen) {
        switch (screen) {
            case SPLASH -> splash();
            case REGISTER -> registration();
            case RESET -> passwordReset();
            case RECOVERY -> recovery();
            default -> login();
        }
    }

    private void splash() {
        body.setGravity(Gravity.CENTER);
        ImageView mark = u.icon(R.drawable.medicare_wordmark, 158);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        mark.setContentDescription(nav.getString(R.string.app_name));
        body.addView(mark);
        u.space(body, 6);
        TextView tag = u.label(body, nav.getString(R.string.app_tagline), 15, u.muted, false);
        tag.setGravity(Gravity.CENTER);
        u.space(body, 14);
        if (s.frame.getBoolean("error")) {
            u.label(body, "MediCare LK could not initialize its local data.", 15, u.danger, false);
            u.button(body, "Try again", 0, () -> { s.frame.remove("error"); nav.display(); s.model.initialize(); });
        } else u.progress(body);
        if (s.motion()) {
            mark.setScaleX(.87f);
            ObjectAnimator.ofFloat(mark, View.SCALE_X, .87f, 1f).setDuration(290).start();
            mark.setAlpha(.3f);
            mark.animate().alpha(1).setDuration(275).start();
        }
    }

    private void login() {
        u.space(body, 16);
        LinearLayout markRow = u.row();
        body.addView(markRow);
        markRow.addView(u.icon(R.drawable.medicare_mark, 46));
        LinearLayout wordmark = u.column();
        LinearLayout.LayoutParams name = new LinearLayout.LayoutParams(0, -2, 1);
        name.setMarginStart(u.dp(11));
        markRow.addView(wordmark, name);
        u.label(wordmark, "MediCare LK", 21, u.ink, true);
        u.space(wordmark, 3);
        u.label(wordmark, nav.getString(R.string.app_tagline), 13, u.muted, false);
        u.space(body, 19);
        LinearLayout banner = u.card(body, u.royal, 16);
        LinearLayout row = u.row();
        banner.addView(row);
        LinearLayout copy = u.column();
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        u.label(copy, "Care that fits\nyour day.", 25, u.white, true);
        u.space(copy, 9);
        u.label(copy, "Find a doctor and manage your visits in one place.", 13, u.fade, false);
        row.addView(u.icon(R.drawable.medicare_hero, 108));
        u.space(body, 22);
        u.headline(body, "Welcome back", "Sign in to your patient account.");
        Ui.Field id = u.field(body, "Email address or phone number", InputType.TYPE_CLASS_TEXT,
                s.frame.getString("identifier", ""));
        u.onText(id.edit(), value -> s.frame.putString("identifier", value));
        Ui.Field password = u.field(body, "Password", PASSWORD, "");
        TextView error = u.label(body, "", 14, u.danger, false);
        error.setVisibility(View.GONE);
        MaterialButton recover = u.button(body, "Forgot Password?", 2, () -> nav.open(RESET));
        MaterialButton submit = u.button(body, "Sign In", 0, null);
        u.click(submit, () -> {
            error.setVisibility(View.GONE);
            if (id.value().trim().isEmpty()) { id.error("Enter your email address or phone number."); return; }
            if (password.value().isEmpty()) { password.error("Enter your password."); return; }
            try { Inputs.identifier(id.value()); }
            catch (Inputs.Invalid invalid) { id.error(invalid.getMessage()); return; }
            String identifier = id.value(), secret = password.value();
            busy(submit, "Signing in…", true);
            recover.setEnabled(false);
            s.run(() -> {
                var patient = s.repo.signIn(identifier, secret);
                return new PatientModel.Start(patient, s.repo.settings(), null);
            }, result -> {
                s.model.account = result.account();
                s.model.apply(result.settings());
                nav.reset(HOME);
                nav.openPendingNotice();
            }, message -> {
                busy(submit, "Sign In", false);
                recover.setEnabled(true);
                error.setText(message);
                error.setVisibility(View.VISIBLE);
            });
        });
        u.space(body, 8);
        u.button(body, "Create Account", 1, () -> nav.open(REGISTER));
        u.space(body, 13);
        TextView demo = u.label(body, "Academic prototype · Fictional healthcare services", 12, u.muted, false);
        demo.setGravity(Gravity.CENTER);
    }

    private void registration() {
        u.top("Create Account");
        u.headline(body, "Create your account", "Enter your name and at least one contact method.");
        Ui.Field name = saved("Full name", NORMAL, "name");
        Ui.Field email = saved("Email address", EMAIL, "email");
        Ui.Field phone = saved("Sri Lankan phone number", InputType.TYPE_CLASS_PHONE, "phone");
        Ui.Field password = u.field(body, "Password", PASSWORD, "");
        u.label(body, "Use 8–128 characters with a letter and a number.", 13, u.muted, false);
        u.space(body, 8);
        Ui.Field confirm = u.field(body, "Confirm password", PASSWORD, "");
        MaterialButton submit = u.button(body, "Create Account", 0, null);
        u.click(submit, () -> {
            if (!registrationFields(name, email, phone, password, confirm)) return;
            String n = name.value(), e = email.value(), p = phone.value(), pass = password.value(), repeat = confirm.value();
            busy(submit, "Creating account…", true);
            s.run(() -> s.repo.register(n, e, p, pass, repeat), code -> showRecovery(code, "Account created"),
                    message -> {
                        busy(submit, "Create Account", false);
                        if (message.toLowerCase(java.util.Locale.ROOT).contains("email")) email.error(message);
                        else if (message.toLowerCase(java.util.Locale.ROOT).contains("phone")) phone.error(message);
                        else u.message(message);
                    });
        });
        u.space(body, 8);
        u.button(body, "Already have an account? Sign In", 2, nav::back);
    }

    private Ui.Field saved(String label, int type, String key) {
        Ui.Field field = u.field(body, label, type, s.frame.getString(key, ""));
        u.onText(field.edit(), value -> s.frame.putString(key, value));
        return field;
    }

    private static boolean registrationFields(Ui.Field name, Ui.Field email, Ui.Field phone, Ui.Field password, Ui.Field confirm) {
        if (name.value().trim().isEmpty()) { name.error("Enter your full name."); return false; }
        try { Inputs.email(email.value()); } catch (Inputs.Invalid invalid) { email.error(invalid.getMessage()); return false; }
        try { Inputs.phone(phone.value()); } catch (Inputs.Invalid invalid) { phone.error(invalid.getMessage()); return false; }
        if (email.value().trim().isEmpty() && phone.value().trim().isEmpty()) {
            email.error("Enter an email address or Sri Lankan phone number.");
            return false;
        }
        return passwordFields(password, confirm);
    }

    static boolean passwordFields(Ui.Field password, Ui.Field confirm) {
        try { Inputs.password(password.value(), confirm.value()); return true; }
        catch (Inputs.Invalid error) {
            (error.getMessage().contains("match") ? confirm : password).error(error.getMessage());
            return false;
        }
    }

    private void passwordReset() {
        u.top("Forgot Password");
        u.headline(body, "Reset your password", "Use the recovery code you saved when creating your account.");
        Ui.Field id = saved("Email address or phone number", InputType.TYPE_CLASS_TEXT, "identifier");
        Ui.Field secret = u.field(body, "Recovery code", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, "");
        Ui.Field password = u.field(body, "New password", PASSWORD, "");
        Ui.Field confirm = u.field(body, "Confirm new password", PASSWORD, "");
        MaterialButton submit = u.button(body, "Reset Password", 0, null);
        u.click(submit, () -> {
            if (id.value().trim().isEmpty()) { id.error("Enter your registered email or phone number."); return; }
            if (secret.value().trim().isEmpty()) { secret.error("Enter your recovery code."); return; }
            if (!passwordFields(password, confirm)) return;
            String contact = id.value(), recovery = secret.value().trim(), pass = password.value(), repeat = confirm.value();
            busy(submit, "Resetting password…", true);
            s.run(() -> s.repo.recover(contact, recovery, pass, repeat), code -> showRecovery(code, "Password updated"), message -> {
                busy(submit, "Reset Password", false);
                secret.error(message);
            });
        });
    }

    private void showRecovery(String code, String title) {
        s.model.recovery = code;
        nav.replace(MainActivity.route(RECOVERY, 0, title));
    }

    private void recovery() {
        u.top("Recovery code", false, 0, "", null);
        body.addView(u.iconTile(R.drawable.ic_shield, 60));
        u.space(body, 14);
        u.headline(body, s.value().isEmpty() ? "Save your recovery code" : s.value(),
                "Save this code somewhere private. You’ll need it to reset your password offline.");
        String code = s.model.recovery;
        if (code != null) {
            LinearLayout card = u.card(body, u.lavender, 18);
            TextView text = u.label(card, code, 19, u.ink, true);
            text.setTextIsSelectable(true);
            u.space(body, 12);
            u.button(body, "Copy Recovery Code", 1, () -> {
                ClipData clip = ClipData.newPlainText("MediCare LK recovery code", code);
                PersistableBundle extras = new PersistableBundle();
                extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                clip.getDescription().setExtras(extras);
                nav.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
                u.message("Recovery code copied.");
            });
            u.space(body, 8);
        }
        u.button(body, "Continue to Sign In", 0, () -> {
            s.model.recovery = null;
            s.model.account = null;
            nav.reset(LOGIN);
        });
    }

    private static void busy(MaterialButton button, String label, boolean busy) {
        button.setText(label);
        button.setEnabled(!busy);
    }
}
