# SocialDesk Browser

Android browser built with Kotlin, Jetpack Compose and Mozilla GeckoView.

## Multi-profile dashboard

- Modern dark control dashboard for ten profile slots: b1 to b10.
- Existing profile context IDs are retained during the initial b1-b10 migration so their existing GeckoView site data remains associated with the same context.
- One persistent GeckoSession per profile in the app process, managed by a shared GeckoRuntime.
- Only the selected profile is attached to the single visible GeckoView panel.
- Each profile stores its last URL and has a separate GeckoView context ID for cookies and web storage.
- Profiles are launched manually, one at a time, from their own dashboard cards; the service loads only the selected profile.
- Optional floating overlay (requires Android's “Display over other apps” permission) shows the active profile, its confirmed completed-task count, and Play/Pause controls.
- Each profile card shows its own confirmed completed-task count; the dashboard shows the combined total.
- The available-balance field is user-editable and stored locally. It is not yet synchronized with a PR.SOCIAL account balance.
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
- Queued task metadata is assigned round-robin to b1–b10 when the user imports tasks.
- Dashboard exposes the task inbox, profile assignment, and an explicit task lifecycle: queued/review required → in progress → awaiting PR.SOCIAL verification → completed, or skipped/failed.
- Choosing “Prendre en charge” opens that task's target URL in its assigned profile. The user performs the requested Instagram action manually.
- “Action effectuée · vérifier” records that the user has returned to PR.SOCIAL to request its verification; it does not mark the task paid or completed.
- Only after the user sees PR.SOCIAL's accepted/validated result and presses “PR.SOCIAL a validé” does SocialDesk mark the task completed and advance to the next task for that profile.
- The per-profile queue does not advance while a task is awaiting platform verification. The runner pauses when the profile is paused and resumes its pending queue when Play is pressed. Only one profile is shown in the visible GeckoView panel at a time.
- The runner does not click Instagram controls, submit forms, or execute engagement actions; the user performs and confirms those actions.
- Play/Pause changes the profile's manual workflow state; it does not suspend the GeckoView page or perform automated interactions.
- Task text is currently supplied by pasting instructions copied from the PR.SOCIAL task page. Live authenticated PR.SOCIAL DOM/API ingestion is not yet connected because the repository does not define a supported task API contract.
- Instagram follow/like/comment/repost/save actions are not automated. The user remains in control of platform interactions and completion confirmation.

## Build

GitHub Actions runs `:app:assembleDebug` and uploads the `SocialDesk-debug-apk` artifact.

Requirements: JDK 17, Android SDK Platform 35, Gradle 8.9.
