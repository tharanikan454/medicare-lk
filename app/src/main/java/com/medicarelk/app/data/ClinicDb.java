package com.medicarelk.app.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.annotation.NonNull;
import static com.medicarelk.app.data.Records.*;

@Database(entities = {Patient.class, Profile.class, MedicalNote.class, Specialty.class, Facility.class,
        Service.class, Doctor.class, LabTest.class, PackageInfo.class, PackageTest.class, Offering.class,
        Slot.class, Appointment.class, AppointmentEvent.class, Notice.class, Preferences.class, Tip.class,
        Promotion.class, Faq.class, SupportRequest.class, CatalogState.class}, version = 3, exportSchema = true)
public abstract class ClinicDb extends RoomDatabase {
    public abstract ClinicDao clinic();

    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE doctors ADD COLUMN catalogRank INTEGER NOT NULL DEFAULT 0");
        }
    };

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("UPDATE facilities SET description=replace(description, ?, ?) WHERE id BETWEEN 1 AND 15",
                    new Object[]{" used to demonstrate patient booking in ", " listing in "});
            db.execSQL("UPDATE facilities SET address=replace(address, ?, ?), hours=replace(hours, ?, ?), "
                            + "description=replace(description, ?, ?) WHERE id IN (16,17)",
                    new Object[]{" (demonstration listing)", " (sample listing)", "(demo)", "(sample hours)",
                            "Facility listing for the MediCare LK demonstration catalog.",
                            "Facility listing for the MediCare LK sample catalog."});
            db.execSQL("UPDATE services SET description=? WHERE kind='package' AND description=?",
                    new Object[]{"A sample bundle of laboratory tests in a single visit.",
                            "A demonstration bundle of laboratory tests in a single visit."});
            db.execSQL("UPDATE services SET description=? WHERE kind='doctor' AND description=?",
                    new Object[]{"A sample specialist profile for browsing consultations and appointment times.",
                            "A demonstration specialist profile for exploring consultations and booking a visit."});
            db.execSQL("UPDATE promotions SET body=? WHERE body=?",
                    new Object[]{"This offer shows an example package. The listed price and appointment times are sample data.",
                            "This demonstration offer points to a fictional booking. The listed price and availability are sample data."});
            db.execSQL("UPDATE faqs SET answer=? WHERE question=? AND answer=?",
                    new Object[]{"You can reserve an online consultation time in the app. The app does not provide video calls.",
                            "What does an online booking include?",
                            "The prototype lets you reserve an online consultation time. A video meeting is outside the demonstration."});
            db.execSQL("UPDATE faqs SET answer=? WHERE question=? AND answer=?",
                    new Object[]{"Requests are saved on this device. A support team does not receive them.",
                            "Are support requests sent?",
                            "Requests are saved locally in this demonstration. A support team does not receive them."});
            db.execSQL("UPDATE notifications SET title=? WHERE eventKey=? AND title=?",
                    new Object[]{"Seasonal check-up offer", "offers:seasonal", "Seasonal check-up offer · demo"});
            db.execSQL("UPDATE notifications SET title=? WHERE eventKey=? AND title=?",
                    new Object[]{"Health promotion", "offers:heart", "Health promotion · demo"});
        }
    };

    public static ClinicDb open(Context context) {
        // Unranked legacy doctors stay available to their existing bookings.
        return Room.databaseBuilder(context.getApplicationContext(), ClinicDb.class, "medicare.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build();
    }
}
