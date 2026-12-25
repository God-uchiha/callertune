# CallerTune Security Checklist

Mark a box only after the check was run. Writing this file or the code does not make a feature security-complete. A failed critical item blocks the release.

## 1. Before writing a feature
- [ ] I read the sections of `SECURITY.md`, `DATA_SECURITY.md` and `THREAT_MODEL.md` that this feature touches.
- [ ] I wrote down what data the feature reads, stores and sends (one line each).
- [ ] The feature works without a new account, and local features stay local.
- [ ] Any new screen is `exported="false"`.

## 2. Adding a permission (critical)
- [ ] The feature, the reason no lesser permission works, and the denied-state behavior are written in `DATA_SECURITY.md` section 3.
- [ ] The app asks at the moment of use, with an explanation.
- [ ] Pass: with the permission denied, the app does not crash and says what to do.

## 3. Adding a dependency (critical)
- [ ] Exact version pinned, official source, https.
- [ ] Checked its known vulnerabilities and last release date.
- [ ] Size and permissions it adds are noted (Linphone adds about 190 MB).
- [ ] Removing it later is possible without losing saved data.

## 4. Connecting an API
- [ ] https only. Timeout set. Offline message shown.
- [ ] No key in code. Keys are typed by the person and stored with `KeyVault`-style encryption.
- [ ] The reply is validated (size, type, fields) before use.
- [ ] Nothing about contacts or calls is sent without the person knowing.

## 5. Adding a cloud service
- [ ] Written reason that it cannot be done locally.
- [ ] `AUTH.md` section 3 followed (server-side authorization, rate limits, deletion).
- [ ] Update `DATA_SECURITY.md` before shipping.

## 6. Changing storage
- [ ] Old saved data still loads after the change (test: install the old version, save data, update, open).
- [ ] Damaged data is handled with a message, not a crash.
- [ ] The new data is covered by **Erase all CallerTune data**.

## 7. Creating a release (critical)
- [ ] `sh tools/run-tests.sh` prints ALL PASSED.
- [ ] `sh tools/security-check.sh` prints SECURITY CHECK PASSED.
- [ ] Build succeeded, debug and release.
- [ ] `versionCode` is higher than the last release and matches `update.json`.
- [ ] Release signed with the real key; no key or password in Git or logs.
- [ ] Tested on at least one Android 7-9 phone and one Android 13+ phone, or the gap is written in the release notes.

## 8. Publishing an APK (critical)
- [ ] SHA-256 computed from the exact uploaded file and copied into `update.json`.
- [ ] `sizeBytes` matches.
- [ ] Release is published before `update.json` is changed.
- [ ] Install-over-old-version test passed on a real phone.

## 9. Pass/fail the machine checks
| Check | Command | Pass |
|---|---|---|
| Pure-Java tests | `sh tools/run-tests.sh` | ALL PASSED |
| Manifest, secrets, logging | `sh tools/security-check.sh` | SECURITY CHECK PASSED |