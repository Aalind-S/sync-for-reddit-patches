# Source audit after v1.10.0-rc.2

The review starts at `63d005d`. The inventory still contains 157 selectable patches, with 150 selected by default. The [settings audit](Morphe-settings.md) records how each patch exposes controls. This pass checked 23 switch declarations against their runtime readers, scanned the standalone settings XML for duplicate keys and ran the existing dependency and shared fingerprint audit.

## Findings and fixes

| Area | Source finding | Fix |
| --- | --- | --- |
| WebView request lifecycle | The active ticket, result and latch were shared mutable fields. A timeout could occur between a callback checking a ticket and writing the result, allowing it to complete the next request. A queued start could also run after its request had expired. | Keep request parameters and completion together. Queued starts check ownership, replies complete only their own slot, and callbacks from older requests cannot mutate a newer slot. Avoid blocking the main thread on a WebView request. |
| Web fallbacks | Buffering an entire error response was unbounded. A 429, 5xx or malformed identity response could look like an expired login and trigger recovery. | Peek at most four MiB plus one byte before replay. Use affirmative authentication failure evidence before refreshing or clearing an existing login. |
| Video comments | The picker could return after the editor or account changed. Deep reply resolution could spend a full timeout on every ancestor while locking the web session. | Bind the picker result and completion to its editor and account. Recheck draft contents before inserting the upload. Share one timeout across ancestor reads and require the same thread and terminal parent throughout the chain. |
| Reddit request scope | Several interceptors recognized a host by an unchecked suffix. | Share one domain-label check for the affected Reddit-only features. |
| Community highlights | Rebuilding the listing from an ID map discarded unrecognized or duplicate live rows. One unreadable supplemental post canceled promotion of all valid highlights. | Preserve native rows and their order. Move only exact promoted entries and verify the identity and subreddit of supplemental results. |
| Settings and styles | Process-wide registries could carry pages and styles from a previous patching run. The gathered screen could miss on-demand XML and had a fixed capacity for grouped fragments. | Scope the registries to the current APK's patcher metadata, decode the settings XML before reading it, keep one copy of each key, and show overflow groups inline. Existing numeric IDs and keys stay in use. |
| Settings backups | The bytecode scan mistook arithmetic literal operands for values assigned by constant instructions. | Record constants only for the relevant DEX constant opcodes. Keep the existing preexisting-value priority and private-key filter. |

## Shared hooks and upstream review

The source scan found no direct dependency cycle. Reviewed the previously listed shared paths for account-scoped profile construction, comment parser status, URI routing, viewer dispatch, post parser, navigation taps, profile chips, post and report menus, and application startup. The picker, settings rows and toolbar hooks still use their existing single entry points. This is a source audit of explicit references. Obfuscated target matching and register layout still need the target APK.

Seven upstream heads match the previously reviewed revisions. Sync Up dev advanced from `e75faf3` to [`9b485a3`](https://github.com/RashKash103/sync-up/commit/9b485a337baf15b8367a4887b2c1b8ff0bf68a5d). Compared source under `patches` and `extensions` separately from the large documentation delta. Linked-row scrolling and highlighting, viewer and site preview styling, new wiki routing, and icon changes are distinct changes for a future integration. The media badges patch only changed wording. No upstream baseline was advanced.

## Verification and device checks

CI runs the settings and dependency source audit and two no-network JVM checks. The JVM tests cover callback ownership, timeouts, duplicate completion and domain-label matching. The build compiles and packages the bundle. No APK was patched, installed or run as part of this review.

For the next user-run APK check, verify that the same patcher process can make two builds with different style and settings selections, that the hub opens with all default patches and that search finds the installed switches. Try picker cancellation, rotation, reopening a second editor and switching the active account before a result returns. Test web session expiry separately from a temporary Reddit error and verify nested replies and manual archive history on the chosen test account.
