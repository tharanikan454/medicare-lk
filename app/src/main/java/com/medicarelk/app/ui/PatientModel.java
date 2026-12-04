package com.medicarelk.app.ui;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.medicarelk.app.MediCareApp;
import com.medicarelk.app.data.ClinicRepository;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class PatientModel extends AndroidViewModel {
    record Start(ClinicRepository.Account account, ClinicRepository.Settings settings, RuntimeException error) {}
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Start> startup = new MutableLiveData<>();
    final ClinicRepository repository;
    ClinicRepository.Account account;
    boolean haptics = true;
    boolean reducedMotion;
    String recovery;

    public PatientModel(@NonNull Application application) {
        super(application);
        repository = ((MediCareApp) application).repository();
        initialize();
    }

    void initialize() {
        run(() -> {
            repository.prepare();
            var restored = repository.restore();
            return new Start(restored, restored == null ? null : repository.settings(), null);
        }, (start, error) -> {
            if (error == null) {
                account = start.account();
                apply(start.settings());
            }
            startup.setValue(error == null ? start : new Start(null, null, error));
        });
    }

    LiveData<Start> startup() { return startup; }

    void apply(ClinicRepository.Settings settings) {
        haptics = settings == null || settings.haptics();
        reducedMotion = settings != null && settings.reducedMotion();
    }

    <T> void run(Supplier<T> task, BiConsumer<T, RuntimeException> callback) {
        executor.execute(() -> {
            T value = null;
            RuntimeException failure = null;
            try { value = task.get(); }
            catch (RuntimeException error) { failure = error; }
            T output = value;
            RuntimeException error = failure;
            main.post(() -> callback.accept(output, error));
        });
    }

    @Override protected void onCleared() { executor.shutdown(); }
}
