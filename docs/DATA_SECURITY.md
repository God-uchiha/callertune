# CallerTune Data Security

## 1. What is collected and where it lives
Everything below stays on the phone. CallerTune has no server and sends no analytics or crash reports.

| Data | Class | Stored in | Leaves the phone? |
|---|---|---|---|
| Contact names, numbers, photos, starred state | Personal, sensitive | read live from Android Contacts; the app keeps a contact's lookup key and display name, and the digits of the number you picked as preferred for a contact who has several (`PhoneStore`) | No. Not copied to any server |
| Contact-specific ringtone choices | Personal | Android Contacts (`CUSTOM_RINGTONE`) plus the app's own list | No |
| Audio file references | Personal | URI and file name in app preferences, with a persisted read grant | No. Audio is never uploaded |
| Call information: ringing number, screening results | Personal, sensitive | app preferences (`ringlog` is cleared when a call ends; screening data is kept until erased) | No |
| Call history (Recents) | Sensitive | not stored by the app; read live when Recents is added, with its own permission | No |
| AI assistant conversations | Sensitive | app preferences on the phone | No. The AI runs on the phone |
| ElevenLabs key, SIP password | Secret | encrypted, Android Keystore | Sent only to the service the person chose |
| Settings, looks, collections | Low | app preferences | No |
| Update information | Public | memory/cache | Request goes to the update address; the request carries no personal data |

## 2. Data minimization
- Ask for a permission only when the feature is opened.
- Contacts are read, not copied. Only lookup keys and names needed to show a saved assignment are kept, plus the preferred number you chose for a contact with several numbers.
- The incoming number is kept only until the call ends, then cleared (`RingLog.takeEnded`), and discarded if older than 3 hours.
- Diagnostics: none are collected. Debug logs stay on the phone and contain no numbers, names, text or keys.

## 3. Permissions and why
| Permission | Why | If denied |
|---|---|---|
| READ_CONTACTS, WRITE_CONTACTS | show contacts and save a per-contact ringtone | contact features say so and offer the settings screen |
| READ_PHONE_STATE | detect call state and choose the SIM when calling | calling falls back to the dialer |
| CALL_PHONE | the Call button | the number opens in the dialer instead |
| USE_FULL_SCREEN_INTENT | show an incoming call over the lock screen | the call shows as a normal notification |
| WAKE_LOCK | keep the screen off while the phone is held to the ear during a call | the screen stays on and a cheek could touch End |
| READ_CALL_LOG | show Recents and a contact's recent calls; read live, never saved or sent | Recents explains why and offers the phone's own call history |
| RECORD_AUDIO | voice assistant speech input | typed input still works |
| POST_NOTIFICATIONS | update and screening notices | no notices |
| WRITE_SETTINGS | set the phone's default ringtone | the app's own default still works |
| INTERNET | updates, ElevenLabs, SIP, AI model download | offline features still work |
| REQUEST_INSTALL_PACKAGES | install a verified update after confirmation | updates open the release page |
| WRITE_EXTERNAL_STORAGE (Android 9 and older only) | save audio on old phones | not requested on newer phones |

## 4. Local storage protection
- `allowBackup="false"`: Android backups and device transfer do not copy app data.
- Secrets use AES-GCM with a non-exportable Keystore key.
- Other preferences are private to the app but not encrypted. On a rooted phone they are readable. Target: encrypt assistant conversations and screening history.
- The share folder holds files only while sharing and is cleaned of leftovers.

## 5. Network
https only. Plain HTTP is allowed solely to `127.0.0.1` for the on-phone AI server. See `docs/SECURITY.md`.

## 6. Retention and deletion
- Ringing number: cleared when the call ends.
- Everything else: kept until the person removes it.
- **Settings, Erase all CallerTune data** removes saved lists, settings, keys, the AI model, cache and audio access, then verifies. Uninstalling also removes app data.
- Ringtones already saved in contacts belong to Android Contacts. Restore settings puts the earlier ones back.

## 7. Backup behavior
Backups are off. After a new phone or reinstall the person sets CallerTune up again. Contact ringtones inside Android Contacts follow the phone's own contact backup.

## 8. Consent and disclosure
- Each permission has a reason shown before the request.
- The AI assistant says it is an AI. It does not record calls. SIP and voice features say what is sent and to whom.
- Contacts, call history and audio are never used for ads and never sent to third parties by CallerTune. If the person uses ElevenLabs or a SIP server, that service receives what the feature needs (text to speak, call traffic) under its own terms.
- Before any release to a public store, publish a plain-language privacy policy that matches this file.