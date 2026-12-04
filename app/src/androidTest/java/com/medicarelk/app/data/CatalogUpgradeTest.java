package com.medicarelk.app.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.medicarelk.app.domain.ClinicTime.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CatalogUpgradeTest {
    @Test public void upgradesVersionOneDatabaseAndKeepsLegacyBookings() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "catalog-upgrade-" + UUID.randomUUID() + ".db";
        File path = context.getDatabasePath(name);
        assertTrue(path.getParentFile().isDirectory() || path.getParentFile().mkdirs());
        LocalDate day = today();
        long legacyTime = millis(day.plusDays(1)) + 8 * 3_600_000;
        try {
            try (SQLiteDatabase legacy = SQLiteDatabase.openOrCreateDatabase(path, null)) {
                createSchema(legacy, 1);
                for (int i = 1; i <= 10; i++) {
                    legacy.execSQL("INSERT INTO specializations (id,name) VALUES (?,?)",
                            new Object[]{i, "Specialty " + i});
                }
                legacy.execSQL("INSERT INTO patients (id,email,passwordHash,recoveryHash,created) "
                        + "VALUES (1,'legacy@example.test','test fixture','test fixture',0)");
                legacy.execSQL("INSERT INTO catalog_state (id,throughDay) VALUES (1,?)",
                        new Object[]{day.plusDays(WINDOW_DAYS - 1).toEpochDay()});
                for (int i = 1; i <= 15; i++) {
                    legacy.execSQL("INSERT INTO facilities (id,name,kind,city,address,hours,description,active) "
                                    + "VALUES (?,?,'Hospital','Colombo','','','',1)",
                            new Object[]{i, i == 1 ? "Legacy Hospital" : "Legacy Facility " + i});
                }
                legacy.execSQL("INSERT INTO services (id,kind,name,description) VALUES (1,'doctor','Legacy Doctor','')");
                legacy.execSQL("INSERT INTO doctors (serviceId,specialtyId,qualifications,years) VALUES (1,1,'Doctor',8)");
                legacy.execSQL("INSERT INTO offerings (id,serviceId,facilityId,feeCents,online,active) VALUES (101,1,1,220000,0,1)");
                legacy.execSQL("INSERT INTO time_slots (id,offeringId,mode,starts,ends,enabled) VALUES (42,101,?,?,?,1)",
                        new Object[]{IN_PERSON, legacyTime, legacyTime + 1_500_000L});
                legacy.execSQL("INSERT INTO appointments (id,patientId,slotId,reservedSlotId,reference,status,feeCents,created,updated) "
                        + "VALUES (1,1,42,42,'MK-V1','CONFIRMED',220000,0,0)");
                legacy.setVersion(1);
            }
            ClinicDb upgraded = Room.databaseBuilder(context, ClinicDb.class, name)
                    .addMigrations(ClinicDb.MIGRATION_1_2, ClinicDb.MIGRATION_2_3).build();
            try {
                DemoCatalog.maintain(upgraded, day);
                DemoCatalog.maintain(upgraded, day);
                ClinicDao dao = upgraded.clinic();
                assertEquals("legacy@example.test", dao.patient(1).email);
                var visit = dao.visit(1, 1);
                assertEquals("MK-V1", visit.reference);
                assertEquals("Legacy Doctor", visit.name);
                assertEquals("Legacy Hospital", visit.facility);
                assertEquals(220000, visit.feeCents);
                assertEquals(legacyTime, visit.starts);
                assertTrue(dao.reserved(42));
                var current = dao.catalog(now(), "doctor", "", "", "", 0, "", 0, Integer.MAX_VALUE, 0);
                assertEquals(10, current.size());
                assertEquals("Dr. Abishalini Tharanikan", current.get(0).name);
                assertNotNull(current.get(0).next);
                assertEquals("Dr. Kajanan Siritharan", current.get(1).name);
            } finally {
                upgraded.close();
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    @Test public void updatesSavedCatalogCopyAndKeepsNoticeReadState() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "copy-upgrade-" + UUID.randomUUID() + ".db";
        File path = context.getDatabasePath(name);
        assertTrue(path.getParentFile().isDirectory() || path.getParentFile().mkdirs());
        try {
            try (SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(path, null)) {
                createSchema(old, 2);
                old.execSQL("INSERT INTO facilities (id,name,kind,city,address,hours,description,active) "
                                + "VALUES (16,'Kilinochchi Hospital','Hospital','Kilinochchi',?,?,?,1)",
                        new Object[]{"Kilinochchi (demonstration listing)", "Daily, 8:30 AM–6:00 PM (demo)",
                                "Facility listing for the MediCare LK demonstration catalog."});
                old.execSQL("INSERT INTO patients (id,email,passwordHash,recoveryHash,created) "
                        + "VALUES (1,'legacy@example.test','test fixture','test fixture',0)");
                old.execSQL("INSERT INTO notifications (id,patientId,promotion,eventKey,category,title,message,seen,created) "
                        + "VALUES (1,1,1,'offers:seasonal','Offers','Seasonal check-up offer · demo','Saved message',1,0)");
                old.execSQL("INSERT INTO promotions (id,title,preview,body) VALUES (1,'Offer','Preview',?)",
                        new Object[]{"This demonstration offer points to a fictional booking. The listed price and availability are sample data."});
                old.execSQL("INSERT INTO faqs (id,category,question,answer) VALUES (1,'Support','Are support requests sent?',?)",
                        new Object[]{"Requests are saved locally in this demonstration. A support team does not receive them."});
                old.setVersion(2);
            }
            ClinicDb upgraded = Room.databaseBuilder(context, ClinicDb.class, name)
                    .addMigrations(ClinicDb.MIGRATION_2_3).build();
            try {
                ClinicDao dao = upgraded.clinic();
                assertEquals("Kilinochchi (sample listing)", dao.facility(16).address);
                assertEquals("Daily, 8:30 AM–6:00 PM (sample hours)", dao.facility(16).hours);
                assertEquals("Seasonal check-up offer", dao.notice(1, 1).title);
                assertEquals("Saved message", dao.notice(1, 1).message);
                assertTrue(dao.notice(1, 1).seen);
                assertTrue(dao.promotion(1).body.contains("example package"));
                assertTrue(dao.faqs("").get(0).answer.startsWith("Requests are saved on this device."));
            } finally {
                upgraded.close();
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private void createSchema(SQLiteDatabase database, int version) throws Exception {
        String schema = "com.medicarelk.app.data.ClinicDb/" + version + ".json";
        JSONObject contents;
        try (InputStream source = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(schema);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[4096];
            for (int read; (read = source.read(chunk)) != -1; ) buffer.write(chunk, 0, read);
            contents = new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8)).getJSONObject("database");
        }
        JSONArray entities = contents.getJSONArray("entities");
        for (int i = 0; i < entities.length(); i++) {
            JSONObject entity = entities.getJSONObject(i);
            String table = entity.getString("tableName");
            database.execSQL(entity.getString("createSql").replace("${TABLE_NAME}", table));
            JSONArray indices = entity.optJSONArray("indices");
            if (indices == null) continue;
            for (int j = 0; j < indices.length(); j++) {
                database.execSQL(indices.getJSONObject(j).getString("createSql").replace("${TABLE_NAME}", table));
            }
        }
        JSONArray setup = contents.getJSONArray("setupQueries");
        for (int i = 0; i < setup.length(); i++) database.execSQL(setup.getString(i));
    }
}
