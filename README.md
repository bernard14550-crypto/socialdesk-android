# Bot by Sylvain

Android browser built with Kotlin, Jetpack Compose and Mozilla GeckoView.

## Included
- Bot by Sylvain branded Android interface.
- GeckoView embedded in the app.
- One visible browser panel at a time.
- Profile creation, renaming, selection and deletion.
- A distinct GeckoSession context ID per profile.
- Persistent context storage between normal app restarts.
- Per-profile context data clearing.
- GeckoView tracking protection enabled.
- Per-profile manual task progress UI.
- Optional foreground notification while manual progress tracking is active.
- GitHub Actions debug APK build.

## Storage isolation
GeckoView's GeckoSessionSettings.Builder.contextId partitions cookie jars and web storage such as LocalStorage between sessions using different context IDs. Context data is cleared with GeckoRuntime.storageController.clearDataForSessionContext(id).

This does not claim every internal cache, history database, download, or browser subsystem is independently partitioned. Those require additional device-level verification.

## Not included
- Browser fingerprint spoofing or identity rotation to bypass platform restrictions.
- Automated social actions.
- Per-profile proxy routing; GeckoView runtime networking must be separately validated before promising proxy isolation.
- A system-wide floating overlay; the current progress bubble is displayed inside the app.

## Build
GitHub Actions runs :app:assembleDebug and uploads the Bot-by-Sylvain-debug-apk artifact.

Requirements: JDK 17, Android SDK Platform 35, Gradle 8.9.
