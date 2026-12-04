package com.medicarelk.app.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import static androidx.room.ForeignKey.CASCADE;
import static androidx.room.ForeignKey.SET_NULL;

public final class Records {
    private Records() {}

    @Entity(tableName = "patients", indices = {@Index(value = "email", unique = true),
            @Index(value = "phone", unique = true), @Index(value = "sessionHash", unique = true)})
    public static class Patient {
        @PrimaryKey(autoGenerate = true) public long id;
        public String email;
        public String phone;
        @NonNull public String passwordHash = "";
        @NonNull public String recoveryHash = "";
        public String sessionHash;
        public long created;
    }

    @Entity(tableName = "profiles", foreignKeys = @ForeignKey(entity = Patient.class,
            parentColumns = "id", childColumns = "patientId", onDelete = CASCADE))
    public static class Profile {
        @PrimaryKey public long patientId;
        @NonNull public String name = "";
        public String birthDate;
        public String photo;
        public long updated;
    }

    @Entity(tableName = "medical_history", foreignKeys = @ForeignKey(entity = Patient.class,
            parentColumns = "id", childColumns = "patientId", onDelete = CASCADE), indices = @Index("patientId"))
    public static class MedicalNote {
        @PrimaryKey(autoGenerate = true) public long id;
        public long patientId;
        @NonNull public String category = "";
        @NonNull public String encryptedNote = "";
        public long created;
        public long updated;
    }

    @Entity(tableName = "specializations", indices = @Index(value = "name", unique = true))
    public static class Specialty {
        @PrimaryKey public long id;
        @NonNull public String name = "";
    }

    @Entity(tableName = "facilities", indices = @Index("city"))
    public static class Facility {
        @PrimaryKey public long id;
        @NonNull public String name = "";
        @NonNull public String kind = "";
        @NonNull public String city = "";
        @NonNull public String address = "";
        @NonNull public String hours = "";
        @NonNull public String description = "";
        public boolean active = true;
    }

    @Entity(tableName = "services", indices = @Index("kind"))
    public static class Service {
        @PrimaryKey public long id;
        @NonNull public String kind = "";
        @NonNull public String name = "";
        @NonNull public String description = "";
    }

    @Entity(tableName = "doctors", foreignKeys = {
            @ForeignKey(entity = Service.class, parentColumns = "id", childColumns = "serviceId", onDelete = CASCADE),
            @ForeignKey(entity = Specialty.class, parentColumns = "id", childColumns = "specialtyId")},
            indices = @Index("specialtyId"))
    public static class Doctor {
        @PrimaryKey public long serviceId;
        public long specialtyId;
        @ColumnInfo(defaultValue = "0") public int catalogRank;
        @NonNull public String qualifications = "";
        public int years;
    }

    @Entity(tableName = "lab_tests", foreignKeys = @ForeignKey(entity = Service.class,
            parentColumns = "id", childColumns = "serviceId", onDelete = CASCADE))
    public static class LabTest {
        @PrimaryKey public long serviceId;
        @NonNull public String preparation = "";
    }

    @Entity(tableName = "health_packages", foreignKeys = @ForeignKey(entity = Service.class,
            parentColumns = "id", childColumns = "serviceId", onDelete = CASCADE))
    public static class PackageInfo {
        @PrimaryKey public long serviceId;
        @NonNull public String preparation = "";
    }

    @Entity(tableName = "package_tests", primaryKeys = {"packageId", "testId"}, foreignKeys = {
            @ForeignKey(entity = PackageInfo.class, parentColumns = "serviceId", childColumns = "packageId", onDelete = CASCADE),
            @ForeignKey(entity = LabTest.class, parentColumns = "serviceId", childColumns = "testId")}, indices = @Index("testId"))
    public static class PackageTest {
        public long packageId;
        public long testId;
    }

    // The shared association represents doctor–facility, lab–facility and package–facility offerings.
    @Entity(tableName = "offerings", foreignKeys = {
            @ForeignKey(entity = Service.class, parentColumns = "id", childColumns = "serviceId"),
            @ForeignKey(entity = Facility.class, parentColumns = "id", childColumns = "facilityId")},
            indices = {@Index(value = {"serviceId", "facilityId"}, unique = true), @Index("facilityId")})
    public static class Offering {
        @PrimaryKey public long id;
        public long serviceId;
        public long facilityId;
        public int feeCents;
        public boolean online;
        public boolean active = true;
    }

    @Entity(tableName = "time_slots", foreignKeys = @ForeignKey(entity = Offering.class,
            parentColumns = "id", childColumns = "offeringId"),
            indices = {@Index(value = {"offeringId", "starts"}, unique = true),
                    @Index(value = {"offeringId", "mode", "starts"})})
    public static class Slot {
        @PrimaryKey(autoGenerate = true) public long id;
        public long offeringId;
        @NonNull public String mode = "";
        public long starts;
        public long ends;
        public boolean enabled = true;
    }

    @Entity(tableName = "appointments", foreignKeys = {
            @ForeignKey(entity = Patient.class, parentColumns = "id", childColumns = "patientId", onDelete = CASCADE),
            @ForeignKey(entity = Slot.class, parentColumns = "id", childColumns = "slotId"),
            @ForeignKey(entity = Slot.class, parentColumns = "id", childColumns = "reservedSlotId")},
            indices = {@Index(value = "reference", unique = true), @Index(value = "reservedSlotId", unique = true),
                    @Index("slotId"), @Index(value = {"patientId", "status"})})
    public static class Appointment {
        @PrimaryKey(autoGenerate = true) public long id;
        public long patientId;
        public long slotId;
        // A nullable, uniquely indexed reservation releases the time while preserving historical slot data.
        public Long reservedSlotId;
        @NonNull public String reference = "";
        @NonNull public String status = "";
        public int feeCents;
        public long created;
        public long updated;
    }

    @Entity(tableName = "appointment_history", foreignKeys = {
            @ForeignKey(entity = Appointment.class, parentColumns = "id", childColumns = "appointmentId", onDelete = CASCADE),
            @ForeignKey(entity = Slot.class, parentColumns = "id", childColumns = "slotId")},
            indices = {@Index("appointmentId"), @Index("slotId")})
    public static class AppointmentEvent {
        @PrimaryKey(autoGenerate = true) public long id;
        public long appointmentId;
        public long slotId;
        @NonNull public String action = "";
        public long created;
    }

    @Entity(tableName = "notifications", foreignKeys = {
            @ForeignKey(entity = Patient.class, parentColumns = "id", childColumns = "patientId", onDelete = CASCADE),
            @ForeignKey(entity = Appointment.class, parentColumns = "id", childColumns = "appointmentId", onDelete = SET_NULL)},
            indices = {@Index(value = {"patientId", "created"}), @Index(value = {"patientId", "eventKey"}, unique = true),
                    @Index("appointmentId")})
    public static class Notice {
        @PrimaryKey(autoGenerate = true) public long id;
        public long patientId;
        public Long appointmentId;
        public Long articleId;
        public boolean promotion;
        public String eventKey;
        @NonNull public String category = "";
        @NonNull public String title = "";
        @NonNull public String message = "";
        public boolean seen;
        public long created;
    }

    @Entity(tableName = "notification_preferences", foreignKeys = @ForeignKey(entity = Patient.class,
            parentColumns = "id", childColumns = "patientId", onDelete = CASCADE))
    public static class Preferences {
        @PrimaryKey public long patientId;
        public boolean reminders = true;
        public boolean dayBefore = true;
        public boolean hourBefore = true;
        public boolean health = true;
        public boolean offers = true;
        public boolean haptics = true;
        public boolean reducedMotion;
    }

    @Entity(tableName = "health_tips", indices = @Index("category"))
    public static class Tip {
        @PrimaryKey public long id;
        @NonNull public String category = "";
        @NonNull public String title = "";
        @NonNull public String preview = "";
        @NonNull public String body = "";
        public String source;
    }

    @Entity(tableName = "promotions", foreignKeys = @ForeignKey(entity = Offering.class,
            parentColumns = "id", childColumns = "offeringId"), indices = @Index("offeringId"))
    public static class Promotion {
        @PrimaryKey public long id;
        public Long offeringId;
        @NonNull public String title = "";
        @NonNull public String preview = "";
        @NonNull public String body = "";
    }

    @Entity(tableName = "faqs", indices = @Index("category"))
    public static class Faq {
        @PrimaryKey public long id;
        @NonNull public String category = "";
        @NonNull public String question = "";
        @NonNull public String answer = "";
    }

    @Entity(tableName = "support_requests", foreignKeys = @ForeignKey(entity = Patient.class,
            parentColumns = "id", childColumns = "patientId", onDelete = CASCADE),
            indices = {@Index("patientId"), @Index(value = "reference", unique = true)})
    public static class SupportRequest {
        @PrimaryKey(autoGenerate = true) public long id;
        public long patientId;
        @NonNull public String reference = "";
        @NonNull public String subject = "";
        @NonNull public String category = "";
        @NonNull public String message = "";
        public long created;
    }

    @Entity(tableName = "catalog_state")
    public static class CatalogState {
        @PrimaryKey public int id = 1;
        public long throughDay;
    }

    public static class Result {
        public long id;
        public long serviceId;
        public long facilityId;
        public String name;
        public String kind;
        public String description;
        public String specialty;
        public String qualifications;
        public int catalogRank;
        public int years;
        public String preparation;
        public String facility;
        public String city;
        public String address;
        public int feeCents;
        public boolean online;
        public Long next;
    }

    public static class Visit {
        public long id;
        public long slotId;
        public long offeringId;
        public String reference;
        public String status;
        public int feeCents;
        public String name;
        public String kind;
        public String specialty;
        public String facility;
        public String mode;
        public long starts;
        public long ends;
    }
}
