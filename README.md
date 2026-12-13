# Clickora

Android text automation starter built with Kotlin, Jetpack Compose and AccessibilityService.

## Features
- Silver / graphite Compose UI.
- Exact visible-text matching in the active accessibility tree.
- User-controlled target text stored locally.
- Explicit Android Accessibility settings opt-in.
- Telegram launch shortcut; account sign-in remains in the official Telegram app.
- GitHub Actions builds a debug APK with JDK 17.

## Build
Run `gradle :app:assembleDebug` with JDK 17 and Android SDK 35 installed, or trigger **Android CI** in GitHub Actions.

Artifact: `clickora-debug-apk`.

## Permissions and safety
The user must explicitly enable the accessibility service in Android settings. The service only clicks an enabled, visible, exact-text match and skips password nodes. It does not collect credentials, authentication codes, or Telegram session data.

## Notes
- Android accessibility events are event-driven; zero latency cannot be guaranteed.
- Some apps expose no readable accessibility text (for example, text drawn into images or custom canvases).
- This initial version uses the accessibility tree, not OCR.
