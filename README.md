# Kashi Live

Standalone native Android TV app in development. Package `ir.kashi.live` uses a local SQLite index and direct HTTPS playback. Kashi TV is a separate project. No launcher replacement, boot receiver, account or relay is required.

## Development checkpoint

Gradle wrapper 8.11.1, JDK 17 or 21, SDK 35. Build with `./gradlew testDebugUnitTest assembleDebug`. On Windows use `gradlew.bat`. The catalog, tests, playback and native view primitives are in place. The activity, phone interaction tests and APK validation are pending. Do not deploy this checkpoint before the activity is integrated.

The primary user flow is Kashi tile → focused editable search → select a channel → native player → return to results → Kashi. Preserve accessibility focus, set-text, clicks, D-pad and media actions on all screens. Use Kashi theme 9 and Vazirmatn. Project documentation is in English and the user interface is Persian.

