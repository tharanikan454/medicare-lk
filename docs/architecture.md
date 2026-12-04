# MediCare LK architecture and data

~~~mermaid
flowchart LR
    UI["Patient fragments and ViewModel"] --> R["ClinicRepository"]
    R --> D["Room ClinicDao and ClinicDb"]
    R --> S["Local session and account security"]
    C["DemoCatalog"] --> D
    R --> W["WorkManager reminder jobs"]
    W --> N["Android notification"]
    D --> DB[("SQLite, schema v3")]
~~~

| Area | Room records |
| --- | --- |
| Account | `patients`, `profiles`, `medical_history` |
| Directory | `specializations`, `facilities`, `services`, `doctors`, `lab_tests`, `health_packages`, `package_tests`, `offerings` |
| Scheduling | `time_slots`, `appointments`, `appointment_history` |
| Updates | `notifications`, `notification_preferences`, `health_tips`, `promotions`, `faqs` |
| Support and seed control | `support_requests`, `catalog_state` |

An offering supplies time slots. A booking joins the patient and the selected slot, while appointment history records changes. Room exports [schemas for versions 1–3](../app/schemas/com.medicarelk.app.data.ClinicDb). `ClinicDb` declares incremental migrations, and `DemoCatalog` seeds directory records. The repository coordinates booking rules and notification preferences. The Android worker posts reminders subject to those preferences and notification permission.
