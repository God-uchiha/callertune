# Rules for AI coding agents working on CallerTune

Read this before changing anything. It applies to every AI tool and every person.

## Project facts
- Native Android, Java + XML, package `com.callertune.app`, minSdk 24, built on a phone with Code On The Go. No computer, no Android Studio.
- App code uses framework APIs only. Libraries: LiteRT-LM 0.19.1 and Linphone SDK 5.3.101. Do not add more without the dependency review in `docs/SECURITY_CHECKLIST.md`.
- Screens extend `BaseActivity` (`prefs`, `open()`, `setText()`, `toast()`, `runAsync()`). Styling goes through `Design` (Appearance Studio). Dialogs use `com.callertune.app.AlertDialog`; never import `android.app.AlertDialog`.
- Documents: `docs/SECURITY.md`, `AUTH.md`, `DATA_SECURITY.md`, `THREAT_MODEL.md`, `SECURITY_CHECKLIST.md`, `SCALABILITY.md`.

## The workflow (do every step, in order)
1. Understand the request. Ask one question only if a wrong guess would be costly.
2. Inspect the existing files that the feature touches. Read before you edit.
3. List related files and what depends on them.
4. Read the relevant parts of the documents.
5. Security review: data read, stored, sent; new permission; new exported component; new dependency.
6. Check Android API levels (minSdk 24). Use only APIs you know exist. If unsure, check the official documentation. Never invent an API.
7. Write a short plan.
8. Implement the smallest change. Keep saved data compatible with older versions.
9. Validate: XML parses, every `R.` reference exists, Java syntax checks.
10. Run `sh tools/run-tests.sh` and `sh tools/security-check.sh`.
11. Regression: confirm existing screens, saved data keys and manifest entries are unchanged unless the task changed them.
12. Compile. If you cannot compile (no Android SDK), say so plainly.
13. Review errors and warnings. Fix or explain each one.
14. Write a report: what changed, what was tested and how, what was NOT tested, known limits.

## Never
- Invent APIs, claim an untested feature works, or mark a failed check as passed.
- Remove or silently change working features, or replace large working files without a reason.
- Put secrets in code, chat, logs or Git. Keys are typed in the app and stored encrypted.
- Bypass a permission, use accessibility tricks, record calls, or listen through the microphone to detect calls.
- Add fake buttons, fake call simulations or placeholder data that looks real.
- Say "success" before the thing is read back or confirmed by Android.
- Export a component without a written reason in `docs/SECURITY.md`.

## Always
- Give complete replacement files with full paths when handing code to the owner. They paste code on a phone and cannot find lines to edit.
- New settings or data must be covered by `DataEraser` (Settings, Erase all CallerTune data).
- Explain Android and phone-maker limits honestly (for example, some dialers ignore contact ringtones).
- A feature is done when it works on a phone and passes the checks, not when the file exists.

## Code rules
- Slow work (contacts, audio, network, files) runs through `runAsync` or a worker thread, never on the main thread.
- Never load every contact or audio file into memory if a query with a limit will do. `People.load` loads all contacts today; do not make this worse, and prefer a paged query for new code.
- Catch specific exceptions, log or show them, never swallow them.
- Strings that the person reads are plain, short and say what to do next.
- Handle: permission denied, file missing, contact deleted, offline, process restart, low storage.

## Feature template (copy for each new feature)
    Feature:
    Files added / changed:
    Data read / stored / sent:
    Permissions added (reason, denied behavior):
    Exported components added (reason):
    Dependencies added (review done?):
    Old saved data still loads? (how tested):
    Erase all covers it? (yes/no):
    Tests run + result:
    Not tested / limits:

## Code review checklist
- [ ] Builds, and `tools/*.sh` pass
- [ ] No new exported component or permission without a doc update
- [ ] No secret, number, name or message text in logs
- [ ] No work on the main thread
- [ ] Errors shown to the person in plain words
- [ ] Old data still loads
- [ ] Erase all covers new data
- [ ] Report lists what was not tested