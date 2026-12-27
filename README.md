# SocialDesk Browser

Android browser built with Kotlin, Jetpack Compose and Mozilla GeckoView.

## Multi-profile dashboard

- Modern dark control dashboard for ten profile slots: b1 to b10.
- Existing profile context IDs are retained during the initial b1-b10 migration so their existing GeckoView site data remains associated with the same context.
- One persistent GeckoSession per profile in the app process, managed by a shared GeckoRuntime.
- Only the selected profile is attached to the single visible GeckoView panel.
- Each profile stores its last URL and has a separate GeckoView context ID for cookies and web storage.
- User-started foreground service can open all ten profile sessions in the background and shows a persistent notification with a stop action.
- Per-profile context data can be cleared from the dashboard.
- A bounded activity log and per-profile runtime states are stored locally.

## GeckoView protections

The existing GeckoView runtime protections are preserved unchanged:
- `setFingerprintingProtection(true)`
- `setFingerprintingProtectionPrivateBrowsing(true)`
- `setFdlibmMathEnabled(true)`

No fingerprint spoofing, identity rotation, or hardware identity emulation is added.

## Session and Android lifecycle limits

Opening ten GeckoSessions does not guarantee that ten hidden pages will continuously execute JavaScript. Android may throttle or suspend background pages, and memory pressure can terminate renderer processes. The foreground service is user-started and declares Android's `specialUse` type for browser-session management, with a manifest subtype explaining this use. Android may still throttle or terminate background work, and distribution through Google Play requires review/approval of this special-use declaration. The app must not promise indefinite background execution. Ten simultaneously loaded pages can use substantial RAM on an 8 GB phone; validate on the target device and reduce the number of loaded pages if the system becomes unstable.

The current service manages browser sessions and their visible state. It does not automate likes, follows, comments, reposts, or other artificial engagement actions.

## Storage isolation

GeckoView's `GeckoSessionSettings.Builder.contextId` partitions cookie jars and web storage such as LocalStorage between sessions using different context IDs. Context data is cleared with `GeckoRuntime.storageController.clearDataForSessionContext(id)`.

This does not claim every internal cache, history database, download, or browser subsystem is independently partitioned. Those require additional device-level verification.


## PR.SOCIAL task inbox (Kotlin)

- Kotlin parser classifies pasted task instructions and extracts valid Instagram URLs.
- Task metadata is stored locally (up to 500 entries) with status, proof-required flag, target URL, and timestamps.
- Queued task metadata is assigned round-robin to b1–b10 when the user imports tasks or starts the background service.
- Dashboard exposes the task inbox, profile assignment, and manual status transitions (review required, in progress, completed, skipped).
- The foreground service distributes queued task records and writes activity logs; it does not execute Instagram engagement actions.
- Task text is currently supplied by pasting instructions copied from the PR.SOCIAL task page. Live authenticated PR.SOCIAL DOM/API ingestion is not yet connected because the repository does not define a supported task API contract.
- Instagram follow/like/comment/repost/save actions are not automated. The user remains in control of platform interactions and completion confirmation.

## Build

GitHub Actions runs `:app:assembleDebug` and uploads the `SocialDesk-debug-apk` artifact.

Requirements: JDK 17, Android SDK Platform 35, Gradle 8.9.
