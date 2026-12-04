# MediCare LK verification

| Check | Expected result | Observed |
| --- | --- | --- |
| Debug app and test APK | Gradle assembles both artifacts | Passed with Gradle 8.13 and Android SDK Platform 36 |
| JVM rules | Contact validation, calendar and money rules pass | Passed, 4 tests |
| Room and patient workflow instrumentation | Migrations, booking operations, reminders and the patient booking UI pass | 10 passed and 1 failed on an Android API 37 emulator. Espresso timed out waiting for window focus during the single end-to-end UI case. The emulator showed a System UI dialog during the run. |

The emulator suite uses fictional test accounts and isolated Room databases. Run `.\gradlew.bat connectedDebugAndroidTest` on Windows or `./gradlew connectedDebugAndroidTest` on macOS/Linux with a compatible emulator or test device.
