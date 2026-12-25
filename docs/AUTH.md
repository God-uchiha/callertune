# CallerTune Authentication and Authorization

## 1. Does CallerTune need accounts?
No. Today there is no CallerTune account, no login and no backend. Every feature either works on the phone alone or talks to a service the person already has their own account with.

| Group | Features | Account needed |
|---|---|---|
| Local only | contact ringtones, audio library, collections, Appearance Studio, call screening, on-phone AI assistant, phone and contacts screens | none |
| Optional online, person's own account | ElevenLabs voice (the person's own key), SIP calling (the person's own SIP account) | the third party's account, entered by the person |
| Update check | reads a public `update.json` and downloads an APK | none |
| Cloud sync, CallerTune accounts, admin access | do not exist | not planned |

Rule: never require an account for local ringtone features.

## 2. Authentication that exists today
- **ElevenLabs:** the person pastes their API key. It is encrypted with Android Keystore and sent only to `api.elevenlabs.io` over https.
- **SIP:** username, server and password are stored encrypted. The password is used only to register with the chosen SIP server.
- **Updates:** no login. Trust comes from SHA-256 plus Android's signing check, not from the server.

## 3. If a CallerTune account is ever added
This is a design for later. Nothing below is built. Do not build it unless a feature truly needs it (cloud sync of settings is the only candidate).

- **Registration:** email + password, or sign-in with a phone's OTP. Verify the email or number before the account is active.
- **Passwords:** never stored or logged by the app; the server stores only a slow salted hash (Argon2id or bcrypt).
- **Login / logout:** logout deletes both tokens from the phone and revokes the refresh token on the server.
- **Sessions:** short-lived access token (15 minutes) plus a rotating refresh token (30 days). Store both encrypted with Android Keystore. A reused refresh token revokes that whole session.
- **Password recovery:** time-limited one-use link or code. Always give the same reply whether or not the address exists.
- **Account deletion:** one button in the app. The server removes the account and synced data within 30 days and says so on screen.
- **Authorization:** the server decides who may read or change data. The app's checks are only for convenience. Every request is checked against the signed-in account's own records.
- **Rate limiting and abuse:** limit logins, recovery requests and API calls per account and per address. These limits protect people. They are not a limit on how many people can install the app.
- **Admin access:** separate admin identity, multi-factor sign-in, audit log, least privilege. Admin tools never share a login with the app.

## 4. Never
- Never trust the client to say who it is or what it may do.
- Never put admin or service credentials in the APK.
- Never share an account between people.