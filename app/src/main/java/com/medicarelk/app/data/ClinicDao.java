package com.medicarelk.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

import static com.medicarelk.app.data.Records.*;

@Dao
public interface ClinicDao {
    String AVAILABLE = "s.enabled=1 AND s.starts>:now AND NOT EXISTS "
            + "(SELECT 1 FROM appointments a WHERE a.reservedSlotId=s.id)";
    String CATALOG = "SELECT o.id, v.id AS serviceId, f.id AS facilityId, v.name, v.kind, v.description, "
            + "sp.name AS specialty, d.qualifications, COALESCE(d.catalogRank,0) AS catalogRank, COALESCE(d.years,0) AS years, "
            + "COALESCE(l.preparation,p.preparation) AS preparation, f.name AS facility, f.city, f.address, "
            + "o.feeCents, o.online, (SELECT MIN(s.starts) FROM time_slots s WHERE s.offeringId=o.id AND "
            + AVAILABLE + " AND (:mode='' OR s.mode=:mode)) AS next "
            + "FROM offerings o JOIN services v ON v.id=o.serviceId JOIN facilities f ON f.id=o.facilityId "
            + "LEFT JOIN doctors d ON d.serviceId=v.id LEFT JOIN specializations sp ON sp.id=d.specialtyId "
            + "LEFT JOIN lab_tests l ON l.serviceId=v.id LEFT JOIN health_packages p ON p.serviceId=v.id "
            + "WHERE o.active=1 AND f.active=1 ";
    String VISITS = "SELECT a.id, a.slotId, a.reference, a.status, a.feeCents, s.offeringId, "
            + "v.name, v.kind, sp.name AS specialty, f.name AS facility, s.mode, s.starts, s.ends "
            + "FROM appointments a JOIN time_slots s ON a.slotId=s.id JOIN offerings o ON s.offeringId=o.id "
            + "JOIN services v ON v.id=o.serviceId JOIN facilities f ON f.id=o.facilityId "
            + "LEFT JOIN doctors d ON d.serviceId=v.id LEFT JOIN specializations sp ON sp.id=d.specialtyId "
            + "WHERE a.patientId=:patient ";

    @Insert long insert(Patient p);
    @Update void update(Patient p);
    @Query("SELECT * FROM patients WHERE email=:value OR phone=:value LIMIT 1") Patient patient(String value);
    @Query("SELECT * FROM patients WHERE id=:id") Patient patient(long id);
    @Query("SELECT * FROM patients WHERE sessionHash=:hash LIMIT 1") Patient session(String hash);
    @Query("UPDATE patients SET sessionHash=NULL WHERE id=:id AND sessionHash=:hash") int closeSession(long id, String hash);
    @Query("DELETE FROM patients WHERE id=:id") int deletePatient(long id);
    @Insert void insert(Profile profile);
    @Update void update(Profile profile);
    @Query("SELECT * FROM profiles WHERE patientId=:patient") Profile profile(long patient);

    @Query("SELECT * FROM medical_history WHERE patientId=:patient ORDER BY updated DESC")
    List<MedicalNote> notes(long patient);
    @Query("SELECT * FROM medical_history WHERE id=:id AND patientId=:patient") MedicalNote note(long patient, long id);
    @Insert long insert(MedicalNote note);
    @Update void update(MedicalNote note);
    @Query("DELETE FROM medical_history WHERE id=:id AND patientId=:patient") int deleteNote(long patient,long id);

    @Insert void specialties(List<Specialty> values);
    @Insert void facilities(List<Facility> values);
    @Insert void services(List<Service> values);
    @Insert void doctors(List<Doctor> values);
    @Insert void tests(List<LabTest> values);
    @Insert void packages(List<PackageInfo> values);
    @Insert void inclusions(List<PackageTest> values);
    @Insert void offerings(List<Offering> values);
    @Insert(onConflict = OnConflictStrategy.IGNORE) void slots(List<Slot> values);
    @Insert void tips(List<Tip> values);
    @Insert void promotions(List<Promotion> values);
    @Insert void faqs(List<Faq> values);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void state(CatalogState state);
    @Query("SELECT * FROM catalog_state WHERE id=1") CatalogState state();
    @Query("SELECT * FROM offerings ORDER BY id") List<Offering> offerings();
    @Query("SELECT EXISTS(SELECT 1 FROM doctors WHERE catalogRank=1)") boolean hasCurrentDoctors();
    @Query("SELECT name FROM specializations ORDER BY name") List<String> specialties();
    @Query("SELECT DISTINCT city FROM facilities WHERE active=1 ORDER BY city") List<String> cities();
    @Query("SELECT * FROM facilities WHERE active=1 AND (:city='' OR city=:city) AND "
            + "(instr(lower(name),:q)>0 OR instr(lower(city),:q)>0 OR instr(lower(kind),:q)>0 "
            + "OR instr(lower(address),:q)>0) ORDER BY name")
    List<Facility> facilities(String q, String city);
    @Query("SELECT * FROM facilities WHERE id=:id AND active=1") Facility facility(long id);
    @Query(CATALOG + "AND (d.serviceId IS NULL OR d.catalogRank>0) AND (:kind='' OR v.kind=:kind) AND (:city='' OR f.city=:city) "
            + "AND (:specialty='' OR sp.name=:specialty) AND (:facility=0 OR f.id=:facility) "
            + "AND (:mode!='Online' OR o.online=1) AND o.feeCents BETWEEN :min AND :max "
            + "AND (instr(lower(v.name),:q)>0 OR instr(lower(f.name),:q)>0 OR instr(lower(f.city),:q)>0 "
            + "OR instr(lower(COALESCE(sp.name,'')),:q)>0) "
            + "AND (:until=0 OR (next IS NOT NULL AND next<=:until)) ORDER BY CASE WHEN d.catalogRank>0 THEN d.catalogRank ELSE 2147483647 END, next IS NULL, next, v.name")
    List<Result> catalog(long now,String kind,String q,String city,String specialty,long facility,
                         String mode,int min,int max,long until);
    @Query(CATALOG + "AND o.id=:id LIMIT 1") Result offering(long id, long now, String mode);
    @Query(CATALOG + "AND v.id=:service ORDER BY f.name") List<Result> alternatives(long service,long now,String mode);
    @Query("SELECT v.name FROM services v JOIN package_tests p ON p.testId=v.id WHERE p.packageId=:id ORDER BY v.name")
    List<String> included(long id);
    @Query("SELECT s.* FROM time_slots s JOIN offerings o ON o.id=s.offeringId "
            + "JOIN facilities f ON f.id=o.facilityId WHERE o.active=1 AND f.active=1 AND "
            + "s.offeringId=:offering AND s.mode=:mode AND s.starts>=:begin AND s.starts<:end AND "
            + AVAILABLE + " ORDER BY s.starts")
    List<Slot> slots(long offering,String mode,long begin,long end,long now);
    @Query("SELECT * FROM time_slots WHERE id=:id") Slot slot(long id);
    @Query("SELECT EXISTS(SELECT 1 FROM appointments WHERE reservedSlotId=:id)") boolean reserved(long id);
    @Query("SELECT EXISTS(SELECT 1 FROM appointments a JOIN time_slots s ON a.slotId=s.id "
            + "WHERE a.patientId=:patient AND a.status='CONFIRMED' AND a.id!=:exclude AND s.starts<:ends AND s.ends>:starts)")
    boolean overlaps(long patient,long exclude,long starts,long ends);

    @Insert long insert(Appointment a);
    @Update void update(Appointment a);
    @Query("SELECT * FROM appointments WHERE id=:id AND patientId=:patient") Appointment appointment(long patient,long id);
    @Query(VISITS + "AND a.status=:status ORDER BY CASE WHEN :status='CONFIRMED' THEN s.starts END ASC, s.starts DESC")
    List<Visit> visits(long patient,String status);
    @Query(VISITS + "AND a.id=:id") Visit visit(long patient,long id);
    @Query(VISITS + "AND a.status='CONFIRMED' AND s.ends<=:now") List<Visit> elapsed(long patient,long now);
    @Query("SELECT COUNT(*) FROM appointments WHERE patientId=:patient") int count(long patient);
    @Insert void insert(AppointmentEvent event);
    @Query("SELECT h.* FROM appointment_history h JOIN appointments a ON a.id=h.appointmentId "
            + "WHERE h.appointmentId=:id AND a.patientId=:patient ORDER BY h.id DESC")
    List<AppointmentEvent> events(long patient,long id);

    @Insert(onConflict = OnConflictStrategy.IGNORE) long insert(Notice notice);
    @Query("SELECT * FROM notifications WHERE patientId=:patient AND (:category='' OR category=:category) "
            + "ORDER BY created DESC,id DESC")
    List<Notice> notices(long patient,String category);
    @Query("SELECT * FROM notifications WHERE patientId=:patient AND id=:id") Notice notice(long patient,long id);
    @Query("SELECT COUNT(*) FROM notifications WHERE patientId=:patient AND seen=0") int unread(long patient);
    @Query("UPDATE notifications SET seen=1 WHERE patientId=:patient AND (:id=0 OR id=:id)")
    void markRead(long patient,long id);
    @Insert void insert(Preferences preferences);
    @Update void update(Preferences preferences);
    @Query("SELECT * FROM notification_preferences WHERE patientId=:patient") Preferences preferences(long patient);

    @Query("SELECT * FROM health_tips WHERE :category='' OR category=:category ORDER BY id")
    List<Tip> tips(String category);
    @Query("SELECT DISTINCT category FROM health_tips ORDER BY category") List<String> tipCategories();
    @Query("SELECT * FROM health_tips WHERE id=:id") Tip tip(long id);
    @Query("SELECT * FROM promotions ORDER BY id") List<Promotion> promotions();
    @Query("SELECT * FROM promotions WHERE id=:id") Promotion promotion(long id);
    @Query("SELECT * FROM faqs WHERE instr(lower(question),:q)>0 OR instr(lower(answer),:q)>0 "
            + "OR instr(lower(category),:q)>0 ORDER BY category,id") List<Faq> faqs(String q);
    @Insert long insert(SupportRequest request);
    @Query("SELECT * FROM support_requests WHERE patientId=:patient ORDER BY created DESC")
    List<SupportRequest> requests(long patient);
}
