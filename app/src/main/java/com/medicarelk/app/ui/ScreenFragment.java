package com.medicarelk.app.ui;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.databinding.FragmentScreenBinding;
import com.medicarelk.app.domain.Inputs;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ScreenFragment extends Fragment {
    MainActivity nav;
    PatientModel model;
    ClinicRepository repo;
    FragmentScreenBinding binding;
    Bundle frame;
    Ui ui;
    private int pending;
    private final ActivityResultLauncher<PickVisualMediaRequest> photo =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null && binding != null && model.account != null)
                    run(() -> repo.updatePhoto(uri), result -> {
                        model.account = result;
                        nav.display();
                    }, ui::message);
            });

    private final ActivityResultLauncher<String> alertPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (binding != null) nav.display();
            });

    void requestAlerts() {
        if (android.os.Build.VERSION.SDK_INT >= 33) alertPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
    }
    void pickPhoto() {
        photo.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle state) {
        nav = (MainActivity) requireActivity();
        model = nav.model;
        if (model == null) model = new androidx.lifecycle.ViewModelProvider(nav).get(PatientModel.class);
        repo = model.repository;
        binding = FragmentScreenBinding.inflate(inflater, container, false);
        frame = nav.current();
        ui = new Ui(this);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        String screen = nav.name();
        switch (screen) {
            case MainActivity.SPLASH, MainActivity.LOGIN, MainActivity.REGISTER, MainActivity.RESET,
                    MainActivity.RECOVERY -> new AuthScreens(this).show(screen);
            default -> {
                if (model.account != null) switch (screen) {
                    case MainActivity.HOME, MainActivity.EXPLORE, "catalog", "service", "facility" -> new ExploreScreens(this).show(screen);
                    case MainActivity.BOOKINGS, "booking", "customize", "review", "success" -> new BookingScreens(this).show(screen);
                    case "notifications", "notice", "tips", "tip", "promotions", "promotion" -> new UpdatesScreens(this).show(screen);
                    default -> new PatientScreens(this).show(screen);
                }
            }
        }
        if (!screen.equals(MainActivity.SPLASH) && motion()) {
            view.setAlpha(.55f);
            view.setTranslationY(ui.dp(5));
            view.animate().alpha(1).translationY(0).setDuration(190).start();
        }
    }

    boolean motion() { return !model.reducedMotion && ValueAnimator.areAnimatorsEnabled(); }
    long id() { return frame.getLong("id"); }
    String value() { return frame.getString("value", ""); }
    LinearLayout body() { return binding.body; }

    <T> void read(Supplier<T> task, Consumer<T> success) {
        var progress = ui.progress(body());
        run(task, value -> { body().removeView(progress); success.accept(value); }, message -> {
            body().removeView(progress);
            ui.empty(body(), com.medicarelk.app.R.drawable.ic_info, "Could not load", message, "Try again", nav::display);
        });
    }

    <T> void run(Supplier<T> task, Consumer<T> success, Consumer<String> error) {
        int token = ++pending;
        model.run(task, (result, failure) -> {
            if (binding == null || token != pending) return;
            if (failure == null) success.accept(result);
            else error.accept(failure instanceof Inputs.Invalid ? failure.getMessage() : "Something went wrong. Please try again.");
        });
    }

    @Override public void onDestroyView() {
        if (binding != null) binding.getRoot().animate().cancel();
        binding = null;
        super.onDestroyView();
    }
}
