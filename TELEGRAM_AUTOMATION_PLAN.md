# Telegram account automation

## Intended flow

1. The user supplies their own Telegram API application credentials (API ID and API hash) inside Clickora.
2. Clickora connects using TDLib's native Android client integration.
3. The user completes Telegram's normal login flow: phone number, one-time login code, and 2-step verification password if enabled.
4. TDLib maintains its encrypted local database using an encryption key held by Android Keystore-backed storage.
5. A user-started foreground service monitors only the configured bot chats and active rules.
6. For a matching bot message, Clickora checks the inline keyboard and its button labels. It only invokes callback buttons (not URL, payment, login, or other button types).
7. The user can pause or stop all automation from the persistent notification and the app.

## Rule settings

Each rule contains:
- bot username / selected bot chat
- exact or contains match for message text
- exact callback button label
- polling / event handling interval
- enabled switch
- optional per-action confirmation
- last matched message and execution result for diagnostics

## Security boundaries

- Never ask the user to send login codes, 2FA passwords, API hash, or session files in chat.
- Login codes and 2FA password must be entered only in the app's authentication screen.
- Do not upload Telegram session data or message contents to GitHub or external servers.
- Store TDLib database locally, encrypted with a user-provided key protected by Android Keystore.
- Never click payment, URL, login, game, or other non-callback buttons automatically.
- Provide an always-visible foreground notification and a stop action.
- Do not attempt to bypass Telegram rate limits, flood waits, or account restrictions.

## Build prerequisite

TDLib is not a plain Kotlin dependency. The official Android example builds the TDLib native library and Java bindings for Android ABIs. The CI pipeline must build/package those native artifacts before the application can provide a real Telegram login and callback execution. See:
- https://github.com/tdlib/td/tree/master/example/android
- https://core.telegram.org/tdlib/docs/

This repository currently contains the initial Clickora app and rule model. A working TDLib login is not claimed until native TDLib artifacts and the authentication/client adapter are integrated and the APK build is verified.
