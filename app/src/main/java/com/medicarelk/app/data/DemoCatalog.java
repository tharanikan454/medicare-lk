package com.medicarelk.app.data;

import com.medicarelk.app.domain.ClinicTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static com.medicarelk.app.data.Records.*;

final class DemoCatalog {
    static final String DOCTOR = "doctor", LAB = "lab", PACKAGE = "package";
    private static final String PREPARATION = "Ask the facility for preparation instructions before your visit.";
    private DemoCatalog() {}

    static void maintain(ClinicDb db, LocalDate today) {
        db.runInTransaction(() -> {
            ClinicDao dao = db.clinic();
            CatalogState state = dao.state();
            if (state == null) {
                seed(dao);
                state = new CatalogState();
                state.throughDay = today.toEpochDay() - 1;
            }
            if (!dao.hasCurrentDoctors()) {
                seedDoctors(dao);
                state.throughDay = today.toEpochDay() - 1;
            }
            long until = today.plusDays(ClinicTime.WINDOW_DAYS - 1).toEpochDay();
            if (state.throughDay >= until) return;
            List<Slot> batch = new ArrayList<>();
            List<Offering> offerings = dao.offerings();
            for (long day = Math.max(today.toEpochDay(), state.throughDay + 1); day <= until; day++) {
                LocalDate date = LocalDate.ofEpochDay(day);
                for (Offering offer : offerings) {
                    if ((date.getDayOfWeek().getValue() + offer.serviceId) % 4 == 0) continue;
                    int shiftedMinutes = offer.serviceId < 100 ? ((int) offer.facilityId % 4) * 30
                            : ((int) offer.id % 3) * 15;
                    int[] hours = {9, 10, 13, 15, 17};
                    for (int i = 0; i < hours.length; i++) {
                        Slot slot = new Slot();
                        slot.offeringId = offer.id;
                        slot.mode = offer.online && i % 2 == 1 ? ClinicTime.ONLINE : ClinicTime.IN_PERSON;
                        slot.starts = date.atTime(LocalTime.of(hours[i], 0).plusMinutes(shiftedMinutes))
                                .atZone(ClinicTime.ZONE).toInstant().toEpochMilli();
                        slot.ends = slot.starts + 25 * 60_000L;
                        batch.add(slot);
                    }
                }
            }
            dao.slots(batch);
            state.throughDay = until;
            dao.state(state);
        });
    }

    private static void seed(ClinicDao dao) {
        String[] specialties = {"General Physician", "Cardiologist", "Dermatologist", "Neurologist",
                "Dentist", "Pediatrician", "Ophthalmologist", "Orthopedic Specialist", "ENT Specialist", "Gynecologist"};
        String[] cities = {"Colombo", "Jaffna", "Kandy", "Galle", "Kilinochchi", "Vavuniya", "Batticaloa",
                "Trincomalee", "Anuradhapura", "Kurunegala", "Colombo", "Kandy", "Jaffna", "Galle", "Batticaloa"};
        String[] centers = {"Lavender Bay", "Palmyra Gate", "Hillcrest Grove", "Coral Point", "Lotus Junction",
                "Cedar Lake", "Lagoon Crest", "Pearl Harbor", "Silver Tank", "Palm Ridge", "Willow Square",
                "Tea Garden", "Northern Grove", "Harbor Walk", "Lotus Shore"};
        String[] labNames = {"Full Blood Count", "Urinalysis", "Blood Sugar Test", "Cholesterol Test",
                "Liver Function Panel", "Kidney Function Panel", "HbA1c Test", "Thyroid Function Panel",
                "Iron Studies", "Vitamin D Test", "Electrolyte Panel", "Vitamin B12 Test", "Calcium Test",
                "Ferritin Test", "Uric Acid Test"};
        String[] labDescriptions = {"A group of measurements of red cells, white cells and platelets.",
                "A laboratory assessment of a urine sample.", "A measurement of glucose in a blood sample.",
                "A laboratory measurement of selected fats in the blood.", "A panel of selected markers related to liver function.",
                "A panel of selected markers related to kidney function.", "A lab measure that reflects longer-term blood glucose.",
                "A panel of markers associated with thyroid activity.", "A group of measurements of iron and iron stores.",
                "A measurement of vitamin D in a blood sample.", "A group of measurements of selected electrolytes.",
                "A measurement of vitamin B12 in a blood sample.", "A measurement of calcium in a blood sample.",
                "A laboratory measurement of ferritin.", "A laboratory measurement of uric acid."};
        String[] packages = {"General Health Package", "Heart Health Package", "Diabetes Screening Package",
                "Full Body Check-up Package", "Basic Wellness Package", "Routine Lab Review", "Everyday Vitality",
                "Active Life Check-up", "Nutrition Review", "Kidney Wellness Package"};
        List<Specialty> groups = new ArrayList<>();
        List<Facility> facilities = new ArrayList<>();
        List<Service> services = new ArrayList<>();
        List<LabTest> labs = new ArrayList<>();
        List<PackageInfo> checkups = new ArrayList<>();
        List<PackageTest> included = new ArrayList<>();
        List<Offering> offerings = new ArrayList<>();
        for (int i = 0; i < specialties.length; i++) {
            Specialty specialty = new Specialty();
            specialty.id = i + 1;
            specialty.name = specialties[i];
            groups.add(specialty);
        }
        for (int i = 0; i < cities.length; i++) {
            Facility facility = new Facility();
            facility.id = i + 1;
            facility.kind = i < 10 ? "Hospital" : "Clinic";
            facility.name = centers[i] + " " + facility.kind;
            facility.city = cities[i];
            facility.address = centers[i] + " precinct, " + cities[i] + " (illustrative address)";
            facility.hours = "Daily, 8:30 AM–6:00 PM";
            facility.description = "A fictional " + facility.kind.toLowerCase(java.util.Locale.ROOT)
                    + " listing in " + facility.city + ".";
            facilities.add(facility);
        }
        for (int i = 0; i < labNames.length; i++) {
            long id = 100 + i;
            services.add(service(id, LAB, labNames[i], labDescriptions[i]));
            LabTest lab = new LabTest();
            lab.serviceId = id;
            lab.preparation = PREPARATION;
            labs.add(lab);
            offerings.add(offering(id, i + 1L, 950 + i * 185, false));
            if (i < 5) offerings.add(offering(id, (i + 6) % cities.length + 1L, 1100 + i * 200, false));
        }
        for (int i = 0; i < packages.length; i++) {
            long id = 200 + i;
            services.add(service(id, PACKAGE, packages[i], "A sample bundle of laboratory tests in a single visit."));
            PackageInfo info = new PackageInfo();
            info.serviceId = id;
            info.preparation = PREPARATION;
            checkups.add(info);
            for (int j = 0; j < (i == 3 ? 6 : 3); j++) {
                PackageTest relation = new PackageTest();
                relation.packageId = id;
                relation.testId = 100 + (i + j * 2) % labNames.length;
                included.add(relation);
            }
            offerings.add(offering(id, i + 1L, 5500 + i * 850, false));
        }
        dao.specialties(groups);
        dao.facilities(facilities);
        dao.services(services);
        dao.tests(labs);
        dao.packages(checkups);
        dao.inclusions(included);
        dao.offerings(offerings);
        seedContent(dao);
    }

    private record DoctorEntry(String name, int specialty, long facility, int fee, boolean online,
                               String role, int years) {}

    private static void seedDoctors(ClinicDao dao) {
        dao.facilities(java.util.Arrays.asList(
                catalogHospital(16, "Kilinochchi Hospital", "Kilinochchi"),
                catalogHospital(17, "Jaffna Hospital", "Jaffna")));
        DoctorEntry[] directory = {
                new DoctorEntry("Abishalini Tharanikan", 1, 16, 1000, true, "Senior Consultant", 18),
                new DoctorEntry("Kajanan Siritharan", 2, 17, 1500, true, "Consultant Cardiologist", 12),
                new DoctorEntry("Nethara Wijesena", 3, 1, 2200, true, "Consultant Dermatologist", 9),
                new DoctorEntry("Aravin Suthakaran", 4, 3, 2500, true, "Consultant Neurologist", 11),
                new DoctorEntry("Malini Samarakoon", 5, 4, 1800, false, "Dental Surgeon", 8),
                new DoctorEntry("Yalini Thevakanthan", 6, 6, 1700, true, "Consultant Pediatrician", 10),
                new DoctorEntry("Dilhan Rathnawela", 7, 7, 2100, false, "Consultant Ophthalmologist", 9),
                new DoctorEntry("Raveen Nallathambi", 8, 8, 2400, false, "Consultant Orthopedic Specialist", 12),
                new DoctorEntry("Sanduni Jayasekara", 9, 9, 1900, true, "Consultant ENT Specialist", 8),
                new DoctorEntry("Tharini Sivanesan", 10, 10, 2300, true, "Consultant Gynecologist", 11)
        };
        List<Service> profiles = new ArrayList<>();
        List<Doctor> doctors = new ArrayList<>();
        List<Offering> consultations = new ArrayList<>();
        for (int i = 0; i < directory.length; i++) {
            DoctorEntry entry = directory[i];
            long serviceId = 31 + i;
            String bio = i == 0
                    ? "Dr. Abishalini Tharanikan keeps her consultation fee affordable so patients have more room in their budget for medicines."
                    : "A sample specialist profile for browsing consultations and appointment times.";
            profiles.add(service(serviceId, DOCTOR, "Dr. " + entry.name(), bio));
            Doctor doctor = new Doctor();
            doctor.serviceId = serviceId;
            doctor.specialtyId = entry.specialty();
            doctor.catalogRank = i + 1;
            doctor.qualifications = entry.role();
            doctor.years = entry.years();
            doctors.add(doctor);
            consultations.add(offering(serviceId, entry.facility(), entry.fee(), entry.online()));
        }
        dao.services(profiles);
        dao.doctors(doctors);
        dao.offerings(consultations);
    }

    private static Facility catalogHospital(long id, String name, String city) {
        Facility facility = new Facility();
        facility.id = id;
        facility.name = name;
        facility.city = city;
        facility.kind = "Hospital";
        facility.address = city + " (sample listing)";
        facility.hours = "Daily, 8:30 AM–6:00 PM (sample hours)";
        facility.description = "Facility listing for the MediCare LK sample catalog.";
        return facility;
    }

    private static Service service(long id, String kind, String name, String description) {
        Service row = new Service();
        row.id = id;
        row.kind = kind;
        row.name = name;
        row.description = description;
        return row;
    }

    private static Offering offering(long service, long facility, int rupees, boolean online) {
        Offering row = new Offering();
        row.id = service * 100 + facility;
        row.serviceId = service;
        row.facilityId = facility;
        row.feeCents = rupees * 100;
        row.online = online;
        return row;
    }

    private static void seedContent(ClinicDao dao) {
        String diet = "https://www.who.int/news-room/fact-sheets/detail/healthy-diet";
        String activity = "https://www.who.int/news-room/fact-sheets/detail/physical-activity";
        String vaccines = "https://www.who.int/health-topics/vaccines-and-immunization";
        String[][] articles = {
            {"Nutrition","Build a colorful plate","Make vegetables, fruit and whole grains easier to reach when planning meals.",diet},
            {"Hydration","Make water easy to reach","Carry water during your usual routine and ask your clinician about any individual fluid guidance.",null},
            {"Movement","Make time for a walk","Start with a route that feels comfortable and choose activities you enjoy.",activity},
            {"Rest","Set a regular bedtime","A consistent wind-down routine can help you make space for rest.",null},
            {"Awareness","Keep vaccination records handy","Bring your vaccination records when you talk with a clinician about which local recommendations apply to you.",vaccines},
            {"Nutrition","Try a wider variety of foods","Plan some meals with pulses, whole grains and seasonal produce.",diet},
            {"Movement","Break up long sitting periods","Try a short movement break between tasks when it is comfortable for you.",activity},
            {"Rest","Plan a quiet evening routine","Choose a repeatable cue, such as dimming the lights or reading, to make space for sleep.",null},
            {"Hydration","Put water on your desk","A bottle or glass within reach can remind you to drink during a busy day.",null},
            {"Awareness","Prepare questions for an appointment","Write down your questions and bring a list of current medications if you choose to share them.",null},
            {"Nutrition","Plan your shopping list","Choose basic ingredients and think about meals you can prepare comfortably during the week.",diet},
            {"Movement","Find an activity you enjoy","Walking, dancing and cycling offer different ways to move according to your ability.",activity},
            {"Rest","Notice your daytime habits","If sleep concerns persist, ask a healthcare professional for advice.",null},
            {"Awareness","Know where to find vaccine guidance","Ask a local health professional for the current schedule relevant to you and your family.",vaccines},
            {"Hydration","Pack water when you travel","Plan ahead if your journey includes long periods away from home.",null},
            {"Nutrition","Compare similar packaged foods","Use the nutrition label as one tool when comparing products.",diet},
            {"Movement","Plan an active break","Schedule a short, comfortable break from prolonged sitting.",activity},
            {"Rest","Keep a simple sleep diary","If you want to discuss sleep at a visit, note your bedtime, wake time and how rested you felt.",null},
            {"Awareness","Organize your health notes","Keep a record of questions and topics you want to bring up at your next consultation.",null},
            {"Awareness","Seasonal visit planning","Before travel or holidays, check the facility's operating hours directly with the provider.",null}
        };
        List<Tip> tips = new ArrayList<>();
        for (int i = 0; i < articles.length; i++) {
            Tip tip = new Tip();
            tip.id = i + 1;
            tip.category = articles[i][0];
            tip.title = articles[i][1];
            tip.preview = articles[i][2];
            tip.body = articles[i][2] + "\n\nGeneral health information. For guidance specific to you, speak with a healthcare professional.";
            tip.source = articles[i][3];
            tips.add(tip);
        }
        String[] offers = {"Seasonal wellness visit", "Heart health check-up", "Routine glucose screening",
                "Full check-up spotlight", "Basic wellness visit", "Routine lab spotlight", "Vitality package", "Active life package"};
        List<Promotion> promotions = new ArrayList<>();
        for (int i = 0; i < offers.length; i++) {
            Promotion offer = new Promotion();
            offer.id = i + 1;
            offer.offeringId = (200 + i) * 100L + i + 1;
            offer.title = offers[i];
            offer.preview = "Explore a sample check-up package and its included tests.";
            offer.body = "This offer shows an example package. The listed price and appointment times are sample data.";
            promotions.add(offer);
        }
        String[][] answers = {
            {"Account","How do I register?","Choose Create Account and enter your name, email or Sri Lankan phone number, and a password. Save your recovery code."},
            {"Account","Can I sign in with a phone number?","Yes. Use any contact identifier stored on your account."},
            {"Account","How do I reset my password?","Choose Forgot Password. Enter your registered email or phone and your saved recovery code."},
            {"Account","Can I restore a lost recovery code?","You can create a new recovery code by changing your password while signed in."},
            {"Booking","How do I find a doctor?","Open Explore and choose Doctors. Search by name, location, facility or specialization."},
            {"Booking","How do I book?","Choose a service, date and time. Review your details and confirm."},
            {"Booking","What does an online booking include?","You can reserve an online consultation time in the app. The app does not provide video calls."},
            {"Booking","How do I reschedule?","Open My Bookings, select an upcoming appointment, then choose Reschedule."},
            {"Booking","How do I cancel a booking?","Open a confirmed appointment in My Bookings and select Cancel Booking."},
            {"Booking","Why is a date unavailable?","Only dates with a future, unreserved slot for the selected service and consultation type can be selected."},
            {"Notifications","Where can I manage reminders?","Open Settings and choose Notifications & reminders."},
            {"Notifications","What if system notifications are off?","Your in-app Notifications screen stays available. Turn on system alerts through Notification Preferences."},
            {"Profile","How do I update my details?","In Profile, select Personal Details. Use the date picker when entering your date of birth."},
            {"Profile","Who can see my medical history?","The app keeps notes in app-private storage and restricts access to the signed-in patient."},
            {"Support","Are support requests sent?","Requests are saved on this device. A support team does not receive them."}
        };
        List<Faq> faqs = new ArrayList<>();
        for (int i = 0; i < answers.length; i++) {
            Faq faq = new Faq();
            faq.id = i + 1;
            faq.category = answers[i][0];
            faq.question = answers[i][1];
            faq.answer = answers[i][2];
            faqs.add(faq);
        }
        dao.tips(tips);
        dao.promotions(promotions);
        dao.faqs(faqs);
    }
}
