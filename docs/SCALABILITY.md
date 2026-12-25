# CallerTune Scalability and Capacity Plan

Honest status: nothing here has been load-tested. The numbers below are arithmetic from stated assumptions, not measurements. Do not quote them as proof of capacity. Prices change; check current prices before deciding.

## 1. What needs a backend today
| Feature | Backend needed? |
|---|---|
| Contact ringtones, audio library, collections, Appearance Studio, call screening, on-phone AI, phone and contacts screens | No. All local, so they scale to any number of installs with no server cost |
| ElevenLabs voice, SIP calling | No CallerTune server. Each person uses their own third-party account |
| Update Center | A static hosted file plus APK downloads. No application server |
| Accounts, cloud sync, shared libraries | Do not exist. Add a backend only if one of these becomes a real feature |

Because the app is local-first, the only part that grows with the number of people is **update delivery**.

## 2. Assumptions (change them when you have real data)
- Registered = installs. Monthly active users (MAU) = 50% of installs.
- Each active device checks for updates 2 times a day (a 12-hour interval).
- Each update check downloads under 2 KB of JSON.
- The APK is 198 MB (the current build, mostly the Linphone SIP library).
- 60% of installs download a new release within the first week.
- Peak request rate = 10 times the daily average.
- Egress cost used for comparison: $0.09 per GB (a typical object-storage-with-egress price; some providers charge no egress).

## 3. Capacity by target
Concurrent users are not the right measure: the app works offline and talks to a server only for update checks, so requests per second matters, not simultaneous users.

| Installs | Checks per day | Avg req/s | Peak req/s | Data per release | Egress at $0.09/GB |
|---|---|---|---|---|---|
| 10 | 10 | 0.00 | 0.0 | 1.2 GB | about $0 |
| 100 | 100 | 0.00 | 0.0 | 11.9 GB | about $1 |
| 1,000 | 1,000 | 0.01 | 0.1 | 119 GB | about $11 |
| 10,000 | 10,000 | 0.12 | 1.2 | 1.2 TB | about $107 |
| 100,000 | 100,000 | 1.2 | 11.6 | 11.9 TB | about $1,069 |
| 1,000,000 | 1,000,000 | 11.6 | 115.7 | 118.8 TB | about $10,692 |

## 4. What changes at each size
- **10 to 1,000:** a free GitHub repository holds `update.json` and release files. Bottleneck: none. Risk: GitHub's fair-use rules for release downloads.
- **10,000:** the JSON still fits any static host. Bottleneck begins to be the 198 MB APK: 1.2 TB per release. Move the APK to object storage with no or low egress fees behind a CDN, and keep `update.json` on a CDN with caching. Shrink the APK (see section 5).
- **100,000:** 12 TB per release. Use a CDN, staged rollout (release to 5%, then 25%, then 100%) so a bad release can be stopped, and a published checksum per file. Add uptime monitoring for the update address.
- **1,000,000:** 119 TB per release. Direct downloads from a single host are not workable or cheap. Use a CDN or a store (Google Play handles delivery and updates itself). Keep the update file tiny and cacheable. Keep `update.json` and the APK on separate paths so the JSON can change instantly while the APK is cached. Add a second, independent update address as a fallback.
- **Database:** none today. If accounts or sync are ever added, plan: stateless API servers behind a load balancer, a managed relational database with connection pooling and indexes on the account id, a cache for hot reads, background jobs for slow work, object storage for audio, and a tested backup and restore. Add each part when a measurement says it is needed, not before.

## 5. Cheaper ways to grow
1. Ship per-ABI APKs (arm64 only for current phones). The saving is not measured yet; measure it before promising a number.
2. Publish through Google Play. Play delivers updates to any number of people and delta-updates them, which removes most delivery cost.
3. Stage rollouts and keep the check interval at 12 hours or more.
4. Make `update.json` cacheable with a short max-age so a CDN absorbs the checks.

## 6. Android app bottlenecks (found in the code)
| Area | Finding | Plan |
|---|---|---|
| Contact loading | `People.load` reads every contact and every number in two queries and holds them in memory | Fine for normal phones. For very large lists, load in pages, cache by lookup key, and load photos only for visible rows. Measure first. |
| Photos | `ContactRow` loads thumbnails per row | Keep decoding off the main thread and reuse results while scrolling |
| Background work | `BaseActivity.runAsync` uses a shared executor | Keep all slow work there |
| Receiver | `PhoneStateReceiver` starts a thread and uses `goAsync` | Finish work quickly; no long jobs in receivers |
| Audio | one player at a time, stopped in `onStop` | Keep releasing players on stop and destroy |
| Storage | the on-phone AI model is about 345 MB | Show the size before download; check free space first |
| Process death | state is saved in preferences and `onSaveInstanceState` | Test by killing the process mid-task |
| Network failure | updates show a message and keep going | Keep timeouts on every request |

## 7. Measurable targets (not yet measured)
| Measure | Target | How to measure |
|---|---|---|
| Cold start to first screen | under 2 seconds on a mid-range phone | `adb shell am start -W` |
| Contacts list on 5,000 contacts | first rows under 1 second, no frozen screen | a test phone with imported contacts; watch for dropped frames |
| Memory with 5,000 contacts | under 150 MB heap | Android profiler or `dumpsys meminfo` |
| Crash-free sessions | 99.5% or better | Play Console vitals, or the person's own bug reports (CallerTune collects none) |
| Update check | under 3 seconds on a normal connection, a clear message offline | manual test on slow and offline networks |

No analytics are added to measure these. Use the phone's own tools and a store's vitals.

## 8. Limits in the code
Reviewed December 2026. There is **no cap on installs, users, devices or accounts**. The only limits are safety limits:
- 15 MB for a received share file (`SharePackage`).
- 64 KB for the update file (`UpdateChecker`).
- 5 contacts for Airtel special tunes. That is Airtel's own rule shown to the person, not a CallerTune limit.
Do not add a user or device cap. Rate limits are only for abuse protection on a future backend.

## 9. Test plan for reliability
| Test | Done? |
|---|---|
| Low-memory phone, large contact list, large ringtone collection | not yet |
| Slow and offline network (update check, model download) | not yet |
| App killed mid-task, phone restarted, permission revoked | not yet |
| Storage failure: audio file removed, storage full | partly handled in code, not yet tested |
| Repeated launches, 50 times in a row | not yet |
| Pure-Java checks (`tools/run-tests.sh`) | yes, 8 checks pass |
| Static security checks (`tools/security-check.sh`) | yes |