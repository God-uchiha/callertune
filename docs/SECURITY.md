# CallerTune Security Policy

Status: written from a real audit of the code (December 2026). Where a rule says "enforced by", the check exists today. Where it says "target", it is not done yet and is listed in `docs/SECURITY_CHECKLIST.md`.

## 1. Principles
1. Contacts, call details and audio stay on the phone. Nothing is uploaded unless the person turns on a feature that needs the internet, and the screen says what is sent.
2. Ask for the least permission, at the moment it is needed, with a plain reason.
3. Never trust input from another app, a file, a network reply or a contact name.
4. Never claim success until Android or a re-read confirms it.

## 2. Secure coding
- Java + XML only. No reflection on user data. No `eval`-like loading of code.
- Every `catch` logs or shows the failure. Empty catch blocks are not allowed.
- Background work uses `BaseActivity.runAsync`. Nothing slow runs on the main thread.
- No hardcoded secrets, keys, passwords or tokens in code, resources, Gradle files or Git. Enforced by `tools/security-check.sh`.

## 3. Android components (current state)
| Component | Exported | Why | Protection |
|---|---|---|---|
| `SplashActivity` | yes | launcher | none needed |
| `SharedActivity` | yes | receives a shared CallerTune file (VIEW/SEND) | accepts only `content://`, size cap 15 MB while copying, format check before use |
| `KeypadActivity` | yes | opens from a tapped phone number (tel:) and is required for the phone app role | it only fills in the number (32 characters at most); it never places a call by itself |
| `CallerTuneInCallService` | yes | Android requires it to tell the phone app about calls | protected by `BIND_INCALL_SERVICE`, which only the system holds; it never hears or records call audio |
| `AssistantActivity` | yes | receives shared text (SEND text/plain) | text is treated as untrusted; it never sends anything by itself (the SMS composer opens for the person to press Send) |
| `ScreeningService` | yes | Android requires it | protected by `BIND_SCREENING_SERVICE`, which only the system holds |
| `PhoneStateReceiver` | **no** (fixed) | system call-state broadcast | was exported, so another app could fake a call ending. Now not exported |
| `UpdateInstallReceiver` | no | install result from Android | explicit intent; the mutable PendingIntent is required by `PackageInstaller` |
| `ShareProvider` | no | lends one file to the app the person picks | read only, path locked to the share folder, canonical-path check |
| all other activities | no | internal | — |

Rule: a new component is `exported="false"` unless a written reason is added to this table.

## 4. Permissions
See the table in `docs/DATA_SECURITY.md`. A new permission needs: the feature that needs it, why no lower permission works, what happens if it is denied, and a line in this file.

## 5. Files and audio
- Audio chosen through the system picker is kept by URI with a persisted read grant, not copied wider than needed.
- Files received from other apps are copied with a byte cap, checked, and deleted if rejected.
- Audio is parsed by Android's own `MediaMetadataRetriever` / `MediaPlayer`. Treat every audio file as hostile: a failure to read it must show a message, never crash the app.
- Paths from outside are never used directly. `ShareProvider` resolves the canonical path and requires its parent to be the share folder.

## 6. Input validation
- Update file: https only, at most 64 KB, integer `versionCode`, https `apkUrl`, 64-character SHA-256.
- APK: SHA-256 must match, package name must match, `versionCode` must be newer, and Android requires the same signing key.
- Phone numbers are compared by `Numbers.same` (last 10 digits). Empty or null never matches.

## 7. Dependencies
- Keep the list short. Today: AndroidX-free app code, LiteRT-LM 0.19.1 (on-phone AI) and Linphone SDK 5.3.101 (SIP).
- Pin exact versions. Never use `+` or `latest`.
- Linphone is downloaded from `download.linphone.org` over https. Target: add Gradle dependency verification (`gradle/verification-metadata.xml`) so a changed file fails the build.
- A new dependency needs the risk review in `docs/SECURITY_CHECKLIST.md`.

## 8. Network
- `network_security.xml` blocks plain HTTP, with one exception: `127.0.0.1` for the AI server that runs on the phone.
- No certificate pinning today. Connections use the system trust store. Never disable certificate checks.
- Every request has a timeout and shows a clear message when offline.
- The update check is gentle on the server: it sends the saved ETag so an unchanged file costs a tiny 304 answer, it lets caches serve the file, each phone adds its own random delay (up to a quarter of the 12-hour interval) so phones do not all ask together, and after a server problem or a 429/503 it waits longer (1 hour, doubling to at most 48 hours, or the server's Retry-After). Being offline never starts a waiting period, and the person's own Check now always works.

## 9. API keys and passwords
- The ElevenLabs key and the SIP password are encrypted with AES-GCM using a key held in Android Keystore (`KeyVault`, `SipStore`). They are never logged.
- Keys are typed by the person in the app. They are never pasted into chat, issues or Git.
- Anything compiled into the APK can be extracted. A key that must stay private belongs on a server, not in the app.

## 10. Logging
- Use `Log.w/e` with a short message and the exception. Never log phone numbers, contact names, message text, keys or passwords.
- Enforced by `tools/security-check.sh` (flags log lines that mention password, key, token, number or message variables).

## 11. Errors
Show a plain message and keep the app usable. Do not show stack traces to the person.

## 12. Data deletion
Settings has **Erase all CallerTune data**. It clears every saved list and setting, the SIP and voice keys, the downloaded AI model, cached files and the saved access to audio files, then re-checks that they are gone. It does not change ringtones already saved in contacts (Restore settings does that).

## 13. Release security
- Release builds are signed with a key stored outside the repository (`release.properties` is git-ignored).
- Never commit a keystore, passwords or `release.properties`.
- Each release: new `versionCode`, SHA-256 published in `update.json`, `tools/security-check.sh` passes.
- The same key must sign every update, or Android refuses the install. Back the key up.

## 14. Checked inside the app
Settings, **Privacy and security check** reads the phone at that moment and shows: whether Android backups are off, whether plain http is blocked, whether the update address uses https, whether the voice key or SIP password is saved (encrypted), how many ringtone choices are remembered, which permissions are on or off, whether CallerTune is the phone app, and whether this is a debug build. It reports only what Android confirms. When a rule in this file changes, change that screen too.

## 15. Reporting a vulnerability
Open a private security advisory on the repository (GitHub: Security, then Report a vulnerability) or email the maintainer. Do not post details in a public issue. Expect a first reply within 7 days. Fixes ship through the in-app Update Center.