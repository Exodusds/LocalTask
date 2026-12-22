# LocalTask

Single-device, offline-first Android to-do app (Kotlin, Jetpack Compose, Room, WorkManager).
Android 10 (API 29) or newer.

## Get the APK

**Android Studio:** open this folder, let Gradle sync, press Run.
(Or `./gradlew assembleDebug`; the APK lands in `app/build/outputs/apk/debug/`.)

**Without Android Studio:** push this folder's contents (including `.github`) to a GitHub
repository. Open the Actions tab, wait for "Build APK", download `LocalTask-debug-apk`,
unzip it and open the APK on your phone (allow installing from that source).

A debug APK built by GitHub is signed with a throwaway key each run. To install a newer
build you may have to uninstall the old one, which erases its data: back up first.
For real use, sign a release build with your own key.

## Behaviour worth knowing

- Checking a task moves it to the Bin; that is also how completion is recorded.
  Project progress dots fall back as old Bin items are permanently deleted.
- Midnight rollover can be delayed by Android's battery saving. It also runs when the app opens.
- With auto-move off, unfinished tasks stay in Today.
- Restoring a task returns it to its section; an overdue one may then move to Pending.
- Data is in the app's private storage, protected by Android's device encryption.
  The database has no separate passphrase encryption (add SQLCipher if you need that).
- Uninstalling erases everything. Exported JSON/CSV files are plain text.
- JSON can be imported (it replaces all data). CSV is export only.
- `USE_EXACT_ALARM` (focus timer) is restricted on Google Play; review before publishing.
