package com.medicarelk.app.notifications;

import android.Manifest;
import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.work.*;

import com.medicarelk.app.MediCareApp;
import com.medicarelk.app.R;
import com.medicarelk.app.data.Records.Preferences;
import com.medicarelk.app.data.Records.Visit;
import com.medicarelk.app.ui.MainActivity;
import java.util.concurrent.TimeUnit;

public final class Reminders extends Worker {
    private static final String CHANNEL = "appointments";
    public static final String NOTICE = "reminderNotice";
    public static final String OWNER = "reminderOwner";

    public Reminders(@NonNull Context context, @NonNull WorkerParameters parameters) { super(context, parameters); }

    public static void channel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Appointment reminders", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Approximate alerts for booked visits");
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        manager.createNotificationChannel(channel);
    }

    public static void plan(Context context, long owner, Visit visit, Preferences prefs) {
        cancel(context, owner, visit.id);
        schedule(context, owner, visit, prefs, ExistingWorkPolicy.REPLACE);
    }

    public static void ensure(Context context, long owner, Visit visit, Preferences prefs) {
        schedule(context, owner, visit, prefs, ExistingWorkPolicy.KEEP);
    }

    private static void schedule(Context context, long owner, Visit visit, Preferences prefs, ExistingWorkPolicy policy) {
        WorkManager manager = WorkManager.getInstance(context);
        for (long minutes : new long[]{1440, 60}) {
            String tag = visitTag(owner, visit.id);
            String unique = tag + ":" + visit.starts + ":" + minutes;
            long delay = visit.starts - TimeUnit.MINUTES.toMillis(minutes) - System.currentTimeMillis();
            boolean enabled = prefs.reminders && (minutes == 1440 ? prefs.dayBefore : prefs.hourBefore);
            if (!enabled || delay <= 0) {
                if (!enabled || policy == ExistingWorkPolicy.REPLACE) manager.cancelUniqueWork(unique);
                continue;
            }
            OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(Reminders.class)
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(new Data.Builder().putLong("owner", owner).putLong("visit", visit.id)
                            .putLong("starts", visit.starts).putLong("minutes", minutes).build())
                    .addTag("patient:" + owner).addTag(tag).build();
            manager.enqueueUniqueWork(unique, policy, request);
        }
    }

    public static void cancel(Context context, long owner, long visit) {
        String tag = visitTag(owner, visit);
        WorkManager.getInstance(context).cancelAllWorkByTag(tag);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.cancel(tag, 60);
        manager.cancel(tag, 1440);
    }
    public static void cancelAccount(Context context, long owner) {
        WorkManager.getInstance(context).cancelAllWorkByTag("patient:" + owner);
    }

    public static void clearVisible(Context context) {
        context.getSystemService(NotificationManager.class).cancelAll();
    }

    private static String visitTag(long owner, long visit) {
        return "appointment:" + owner + ":" + visit;
    }

    @NonNull @Override public Result doWork() {
        Context context = getApplicationContext();
        long owner = getInputData().getLong("owner", 0);
        long visit = getInputData().getLong("visit", 0);
        long starts = getInputData().getLong("starts", 0);
        long minutes = getInputData().getLong("minutes", 0);
        var repository = ((MediCareApp) context).repository();
        try {
            long notice = repository.reminder(owner, visit, starts, minutes);
            if (notice > 0 && !isStopped() && repository.ownsActiveSession(owner)) post(context, owner, visit, minutes, notice);
            return Result.success();
        } catch (RuntimeException error) {
            return getRunAttemptCount() < 3 ? Result.retry() : Result.failure();
        }
    }

    private static void post(Context context, long owner, long visit, long minutes, long notice) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        Intent intent = new Intent(context, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(OWNER, owner).putExtra(NOTICE, notice);
        intent.setData(android.net.Uri.parse("medicare://reminder/" + notice));
        PendingIntent click = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification).setContentTitle("MediCare LK")
                .setContentText("You have an upcoming appointment.").setContentIntent(click)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).build();
        context.getSystemService(NotificationManager.class).notify(visitTag(owner, visit), (int) minutes, notification);
    }
}
