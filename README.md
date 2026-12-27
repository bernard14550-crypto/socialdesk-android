# SocialDesk Browser

Android browser built with Kotlin, Jetpack Compose and Mozilla GeckoView.

## Multi-profile dashboard

- Modern dark control dashboard for ten profile slots: b1 to b10.
- Existing profile context IDs are retained during the initial b1-b10 migration so their existing GeckoView site data remains associated with the same context.
- One persistent GeckoSession per profile in the app process, managed by a shared GeckoRuntime.
- Only the selected profile is attached to the single visible GeckoView panel.
- Each profile stores its last URL and has a separate GeckoView context ID for cookies and web storage.
- Profiles are launched manually, one at a time, from their own dashboard cards; the service loads only the selected profile.
- Each launched profile gets its own floating bubble (requires Android's “Display over other apps” permission), with task counts, Pause/Play and a shortcut back to that profile.
- Per-profile context data can be cleared from the dashboard.

## GeckoView protections

The existing GeckoView runtime protections are preserved unchanged:
- `setFingerprintingProtection(true)`
- `setFingerprintingProtectionPrivateBrowsing(true)`
- `setFdlibmMathEnabled(true)`

No fingerprint spoofing, identity rotation, or hardware identity emulation is added.

## Script Studio and isolated JavaScript runtime

- Imported scripts remain in app-private storage and can be edited, exported or deleted.
- JavaScript scripts can be launched for a selected profile label (b1–b10), with per-profile/script status, pause, resume and stop controls.
- The runtime is Rhino running on a background executor with safe standard JavaScript objects. It exposes only a minimal `print(...)` logging function.
- Java/Android classes are hidden from scripts. No Android context, filesystem, network client, GeckoView session, browser DOM, cookies, account credentials or PR.SOCIAL API is exposed.
- Execution is limited to 1,000,000 interpreter instructions and 30 seconds. Pause/stop are cooperative and are checked at interpreter instruction checkpoints.
- This is a local JavaScript sandbox for calculations and text transformations. It cannot control websites or perform Instagram/PR.SOCIAL engagement tasks.
- Python, Java, Kotlin, Bash and other imported formats remain storable/exportable but are not executable in this build.

## Platform task workflow

PR.SOCIAL and Instagram actions remain user-controlled. The task dashboard can organize copied task instructions and record status, but it does not click controls, submit forms, claim tasks, upload proof, or automate likes/follows/comments. Use the platform's own approved tools and limits.

## Android lifecycle limits

Android may throttle background work and hidden GeckoView pages. Ten loaded pages can use substantial memory; validate on the target phone and reduce simultaneously loaded sessions if needed.

## Build

GitHub Actions runs `:app:assembleDebug` and uploads the `SocialDesk-debug-apk` artifact.

Requirements: JDK 17, Android SDK Platform 35, Gradle 8.9.
