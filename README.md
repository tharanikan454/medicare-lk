# MediCare LK

MediCare LK is an academic Android prototype that explores the patient side of finding healthcare services and managing appointments. The app runs on one device with a seeded demonstration catalogue and a local Room database. Use a demo account and fictional health information.

## Patient workflows

- Register or sign in locally with email or phone, and use an account recovery code.
- Search demonstration doctors, facilities, lab tests and health packages, with filters for location, speciality and availability where available.
- Choose a service and time, then book, reschedule or cancel a visit and review appointment history.
- Manage a profile, personal notes and notification preferences, and see reminders, tips, promotions and support requests.

Doctors are catalogue entries in the patient experience. Appointments and support requests are stored locally, and reminders are scheduled through WorkManager.

## Stack

| Area | Implementation |
| --- | --- |
| Application | Java 17, AndroidX fragments and navigation, Material Components, ViewModel and LiveData |
| Storage | Room 2.7.2 over SQLite, DAO and repository layer, schema version 3 |
| Scheduling | WorkManager 2.10.2 and Android notifications |
| Build | Android Gradle Plugin 8.13.2, Gradle 8.13, compile/target API 36, minimum API 26 |
| Testing | JUnit 4, AndroidX Test and Espresso |

## Run on an emulator or phone

1. Open the repository root in Android Studio and sync Gradle. Install Android SDK Platform 36 and the Build Tools requested during sync. Use JDK 17 or 21 for Gradle.
2. Select the `app` run configuration and an API 26 or later device. Use API 33 or later to try the notification permission flow.
3. Run the app and register a fictional account. Browse the seeded catalogue, open an offering, then select an available time to create a demo booking.

| Check | Windows Gradle command |
| --- | --- |
| Debug build and JVM tests | `.\gradlew.bat assembleDebug testDebugUnitTest` |
| Instrumented tests on the connected device | `.\gradlew.bat connectedDebugAndroidTest` |

On macOS or Linux, use `./gradlew` in place of `.\gradlew.bat`.

## Implementation and evidence

- [Architecture and Room data model](docs/architecture.md)
- [Verification and test scope](docs/testing.md)
- [Exported Room schemas](app/schemas/com.medicarelk.app.data.ClinicDb)

<img src="docs/screenshots/welcome.png" width="310" alt="MediCare LK sign-in screen on Android">

The demonstrator has no shared patient service or live provider scheduling. The catalogue, booking availability and alerts are local.
