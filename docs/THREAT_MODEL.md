# CallerTune Threat Model

Scope: the Android app and its public update file. There is no backend. Likelihood and severity: Low / Medium / High.

## Assets
Contacts and numbers; call activity; assistant conversations; ElevenLabs key and SIP password; the signing key; the update channel; the person's trust that a ringtone change is real.

## Trust boundaries
1. Other apps on the phone, which can send intents and files.
2. Files the person picks or receives (audio, CallerTune share files).
3. The internet: GitHub (updates), ElevenLabs, SIP server, Linphone downloads, model download.
4. The Android contacts provider and telephony system, which are trusted but can behave differently by maker.
5. Someone with the unlocked or rooted phone.

## Attackers
A malicious app on the same phone; someone who sends a crafted file; a network attacker; a compromised GitHub account or CDN; a person with brief physical access; a careless developer (the most likely).

## Threats
| # | Threat | Impact | Likelihood | Severity | Mitigation | How to verify |
|---|---|---|---|---|---|---|
| 1 | Fake `PHONE_STATE` broadcast from another app triggers ringtone rotation | contacts' ringtones changed without a call | Medium (was exported) | Medium | receiver is not exported | `security-check.sh` fails if the receiver is exported; test: `adb shell am broadcast -a android.intent.action.PHONE_STATE -n com.callertune.app/.PhoneStateReceiver` is refused |
| 2 | Malicious audio or share file crashes or exploits the parser | crash, or a platform parser bug | Low | Medium | 15 MB cap while copying, format check, parsing by the system with errors caught, file deleted if rejected | open a 0-byte, a truncated and a renamed non-audio file; app must show a message |
| 3 | Fake update (hijacked repo or network) | malicious code installed | Low | High | https only, SHA-256 required, package and version checked, Android enforces the same signing key, person confirms | change one byte of the APK: the app must refuse |
| 4 | Lost or leaked signing key | attacker can ship updates; real updates impossible | Low | High | key kept outside Git, backed up, password not in code | `security-check.sh` scans for keystores and passwords |
| 5 | Secrets leak through logs or Git | stolen ElevenLabs or SIP access | Medium | High | keys encrypted, never logged, never in code | `security-check.sh`; code review of every new `Log` call |
| 6 | Local data read on a rooted or borrowed phone | exposure of contact keys, assistant text, screening history | Low | Medium | private storage, backups off, erase button; target: encrypt conversations | manual review; erase test |
| 7 | Prompt injection through shared text or caller messages | the AI is steered into unsafe text | Medium | Low | the AI cannot act by itself: no auto-send, no access to contacts, a person presses Send | try an injection prompt; check that no action fires |
| 8 | Dependency supply chain (Linphone, LiteRT-LM) | malicious or vulnerable native code | Low | High | pinned versions, https sources; target: Gradle dependency verification and a review at every bump | CI dependency check; checklist section 3 |
| 9 | Misleading success messages | person thinks a ringtone is set when the phone ignores it | Medium | Medium | the app re-reads the contact and says Verified only when it matches; limits of makers are stated | assign, then read back through the Contacts provider |
| 10 | Excess permissions or silent permission growth | privacy loss | Medium | Medium | table in `DATA_SECURITY.md`; a new permission needs review | `security-check.sh` compares the manifest with the approved list |
| 11 | Intent redirection through a mutable PendingIntent | another app runs actions as CallerTune | Low | Medium | the install PendingIntent has an explicit component and a non-exported receiver; the other one is immutable | manifest and code review |
| 12 | Cloud misconfiguration | public data or wrong update file | Low | Medium | there is no cloud database or bucket; the only hosted file is a public JSON in a public repo | check that the repo holds no secrets and only `update.json` plus releases |
| 13 | API abuse of a backend | not applicable today | — | — | no backend exists | revisit if one is added (see AUTH.md) |
| 14 | Authentication weaknesses | not applicable today (no accounts) | — | — | see AUTH.md | revisit if accounts are added |

## Known gaps (honest list)
- Conversations and screening history are not encrypted.
- No Gradle dependency verification yet.
- No automated tests that run on a device from this workspace; only the plain-Java checks in `tools/run-tests.sh` run here.
- A private CallerTune file received from someone is trusted for format only, not for who sent it.