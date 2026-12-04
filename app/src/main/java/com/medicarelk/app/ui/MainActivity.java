package com.medicarelk.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import com.medicarelk.app.R;
import com.medicarelk.app.databinding.ActivityMainBinding;
import com.medicarelk.app.notifications.Reminders;
import java.util.ArrayList;

public final class MainActivity extends AppCompatActivity {
    static final String SPLASH = "splash", LOGIN = "login", REGISTER = "register", RESET = "reset", RECOVERY = "recovery";
    static final String HOME = "home", EXPLORE = "explore", BOOKINGS = "bookings", PROFILE = "profile";
    private boolean initialized;
    private boolean selectingTab;
    private long pendingNotice;
    private long pendingOwner;
    private ActivityMainBinding binding;
    private final ArrayList<Bundle> stack = new ArrayList<>();
    PatientModel model;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, window) -> {
            Insets bars = window.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = window.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
        if (state != null) {
            @SuppressWarnings("deprecation") ArrayList<Bundle> saved = state.getParcelableArrayList("routes");
            if (saved != null) stack.addAll(saved);
            pendingNotice = state.getLong("pendingNotice");
            pendingOwner = state.getLong("pendingOwner");
        } else receive(getIntent());
        model = new ViewModelProvider(this).get(PatientModel.class);
        binding.nav.setOnItemSelectedListener(item -> {
            if (selectingTab) return true;
            if (!initialized || model.account == null || getSupportFragmentManager().isStateSaved()) return false;
            int id = item.getItemId();
            String destination = id == R.id.tab_explore ? EXPLORE
                    : id == R.id.tab_bookings ? BOOKINGS : id == R.id.tab_profile ? PROFILE : HOME;
            selectingTab = true;
            try {
                tab(destination);
                return true;
            } finally {
                selectingTab = false;
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back(); }
        });
        model.startup().observe(this, start -> {
            if (start.error() != null) {
                if (stack.isEmpty()) stack.add(route(SPLASH, 0, ""));
                current().putBoolean("error", true);
                display();
                return;
            }
            current().remove("error");
            boolean signedIn = model.account != null;
            if (!initialized) {
                initialized = true;
                if (stack.isEmpty() || name().equals(SPLASH) || (signedIn && auth(name())) || (!signedIn && !auth(name())))
                    reset(signedIn ? HOME : LOGIN);
                else display();
                openPendingNotice();
            }
        });
        if (!initialized && stack.isEmpty()) {
            stack.add(route(SPLASH, 0, ""));
            display();
        }
    }

    static Bundle route(String name, long id, String value) {
        Bundle frame = new Bundle();
        frame.putString("screen", name);
        frame.putLong("id", id);
        frame.putString("value", value);
        return frame;
    }

    Bundle current() { return stack.isEmpty() ? new Bundle() : stack.get(stack.size() - 1); }
    String name() { return current().getString("screen", SPLASH); }

    private static boolean auth(String name) {
        return LOGIN.equals(name) || REGISTER.equals(name) || RESET.equals(name) || RECOVERY.equals(name);
    }

    void open(String name) { open(name, 0, ""); }
    void open(String name, long id) { open(name, id, ""); }
    void open(String name, long id, String value) { open(route(name, id, value)); }
    void open(Bundle frame) {
        if (model.account == null && !auth(frame.getString("screen"))) { reset(LOGIN); return; }
        stack.add(frame);
        display();
    }

    void replace(Bundle frame) {
        if (!stack.isEmpty()) stack.remove(stack.size() - 1);
        stack.add(frame);
        display();
    }

    void reset(String target) {
        stack.clear();
        stack.add(route(target, 0, ""));
        display();
    }

    void tab(String tab) { if (model.account != null && !tab.equals(name())) reset(tab); }

    void back() {
        if (stack.size() > 1) {
            stack.remove(stack.size() - 1);
            display();
        } else if (model.account != null && !name().equals(HOME)) reset(HOME);
        else finish();
    }

    void openPendingNotice() {
        long notice = pendingNotice;
        long owner = pendingOwner;
        if (model.account == null) return;
        pendingNotice = 0;
        pendingOwner = 0;
        if (notice > 0 && owner == model.account.id()) open("notice", notice);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        receive(intent);
        if (initialized) openPendingNotice();
    }

    private void receive(Intent intent) {
        if (intent == null) return;
        pendingNotice = intent.getLongExtra(Reminders.NOTICE, 0);
        pendingOwner = intent.getLongExtra(Reminders.OWNER, 0);
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle out) {
        out.putParcelableArrayList("routes", stack);
        out.putLong("pendingNotice", pendingNotice);
        out.putLong("pendingOwner", pendingOwner);
        super.onSaveInstanceState(out);
    }

    void display() {
        if (isFinishing() || getSupportFragmentManager().isStateSaved()) return;
        hideKeyboard();
        getSupportFragmentManager().beginTransaction().setReorderingAllowed(true)
                .replace(R.id.host, new ScreenFragment()).commitNow();
        updateChrome();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private void updateChrome() {
        if (binding == null) return;
        int nav = model.account == null ? 0 : switch (name()) {
            case HOME -> R.id.tab_home;
            case EXPLORE -> R.id.tab_explore;
            case BOOKINGS -> R.id.tab_bookings;
            case PROFILE -> R.id.tab_profile;
            default -> 0;
        };
        binding.navCard.setVisibility(nav == 0 ? View.GONE : View.VISIBLE);
        if (nav != 0 && !selectingTab && binding.nav.getSelectedItemId() != nav) {
            selectingTab = true;
            binding.nav.setSelectedItemId(nav);
            selectingTab = false;
        }
    }
}
