# SocialDesk Android

Starter Android app built with Kotlin and Jetpack Compose.

## Included
- Dashboard with profile creation, selection and deletion.
- Profile names persisted locally with SharedPreferences.
- One in-app WebView panel at a time.
- GitHub Actions workflow to build a debug APK.

## Important limitation
This starter does not isolate WebView cookies, local storage or sessions between profiles. Android WebView uses shared app-level storage here. Do not use it as a multi-account isolated browser until proper per-profile storage isolation has been designed and tested.

Social-network activity is manual; this app does not automate follows, likes, messaging, or attempts to bypass platform restrictions.

## Build
Open the Actions tab in GitHub and run Build SocialDesk APK (or push a commit to the default branch). When the workflow succeeds, download the artifact named SocialDesk-debug-apk. It contains app-debug.apk.

## Local build requirements
- JDK 17
- Android SDK Platform 35
- Gradle 8.9
