# CallerTune

An Android phone app for personal ringtones. Give each contact their own sound, or a list of sounds that rotate. It also includes a phone app (dialer), keypad, recent calls, an optional AI call assistant, and an in-app update center.

Built in Java with XML layouts, directly on an Android phone with [Code On The Go](https://github.com/appdevforall/CodeOnTheGo). No computer or Android Studio is needed.

## Features

- **Contact ringtones.** Pick an audio file for a contact and CallerTune writes it to Android's own contact ringtone setting, then reads it back to confirm it saved. Restore the earlier ringtone any time.
- **Ringtone collections.** Give a contact several ringtones that rotate or shuffle after each call.
- **Sharing.** Send a ringtone package to someone else's CallerTune.
- **Phone app.** Contacts with search and favourites, keypad, recent calls, and a call screen with mute, speaker, hold, keypad, add call and merge. You choose whether to make it your default phone app. It does not take over unless you ask.
- **AI call assistant (optional).** Runs on the phone with an on-device model, or with your own ElevenLabs key. Off unless you set it up.
- **SIP calling (optional).** Uses the Linphone SDK with an account you provide.
- **Appearance Studio.** Colours, wallpaper, blur, motion and layout.
- **Update Center.** Checks a hosted `update.json`, downloads the APK, verifies its SHA-256, and hands it to Android's installer. Nothing installs without your confirmation.
- **Local diagnostics.** Crashes and problems are recorded on the phone only, with no names, numbers, keys or audio. Nothing is uploaded.

## Privacy

- Contacts, ringtones and settings stay on your phone.
- The app contacts the internet only to check for updates, and for optional services you set up yourself (ElevenLabs, a SIP server).
- Your ElevenLabs key and SIP password are typed into the app and stored encrypted with Android Keystore. They are never in the source code.

## Permissions

| Permission | Why |
|---|---|
| Contacts (read, write) | Show contacts and set their ringtone |
| Phone state, call log, make calls | Phone app features and rotating ringtones |
| Notifications, full-screen intent | Call notifications |
| Record audio | Voice assistant, only when you use it |
| Internet | Update check and optional services |
| Install packages | Hand a downloaded update to Android's installer |
| Modify system settings | Set the default phone ringtone, only if you ask |

## Limits you should know about

- Some phone makers and dialer apps ignore contact ringtones. If a call still plays the default sound, try the phone's own dialer, check silent mode, and check for a per-SIM ringtone setting on dual-SIM phones.
- Calls in WhatsApp and similar apps never use contact ringtones.
- The APK is large (about 190 MB) because it includes the Linphone SDK and an on-device AI library.

## Build

Requirements: Java 17, Android SDK 36, minimum Android 7.0 (API 24).

On a phone: open the project folder in Code On The Go and run a debug build.

On a computer:

```
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

Before sending changes, run the two checks:

```
sh tools/run-tests.sh
sh tools/security-check.sh
```

### Releases

Raise `versionCode` and `versionName` in `app/build.gradle.kts`, build, upload the APK to a release, then update the hosted `update.json` with the new `versionCode` and the APK's SHA-256. The `versionCode` must be higher than the one already installed, or the app will not offer the update.

Never commit a keystore, `release.properties` or `local.properties`. They are in `.gitignore`.

## Licence

CallerTune is released under the GNU Affero General Public License v3.0 (see `LICENSE`). It uses the [Linphone SDK](https://github.com/BelledonneCommunications/linphone-sdk), which is also available under the AGPL, and an on-device AI library under its own licence. If you distribute a build, you must share its source under the same terms.
