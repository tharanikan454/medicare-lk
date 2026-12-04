package com.medicarelk.app;

import android.app.Application;
import com.medicarelk.app.data.ClinicDb;
import com.medicarelk.app.data.ClinicRepository;
import com.medicarelk.app.notifications.Reminders;

public final class MediCareApp extends Application {
    private ClinicRepository repository;
    @Override public void onCreate() {
        super.onCreate();
        repository = new ClinicRepository(this, ClinicDb.open(this));
        Reminders.channel(this);
    }
    public ClinicRepository repository() { return repository; }
}
