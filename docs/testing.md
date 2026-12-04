# MediCare LK verification

| Check | Expected result | Observed |
| --- | --- | --- |
| Debug app and test APK | Gradle assembles both artifacts | Passed with Gradle 8.13 and Android SDK Platform 36 |
| JVM rules | Contact validation, calendar and money rules pass | Passed, 4 tests |
| Room and patient workflow instrumentation | Migrations, booking operations, reminders and the patient booking UI pass | The Android API 37 full run passed 10 cases. Espresso timed out waiting for window focus in the UI case while the emulator displayed a System UI dialog. The UI case passed on an isolated rerun after the dialog was dismissed. All 11 cases passed across the two runs. |

The emulator suite uses fictional test accounts and isolated Room databases. Run `.\gradlew.bat connectedDebugAndroidTest` on Windows or `./gradlew connectedDebugAndroidTest` on macOS/Linux with a compatible emulator or test device.
