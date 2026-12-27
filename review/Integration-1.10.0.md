# Integration checkpoint after Stage 21

## Stage 22 · Video comments

Adapted IMXEren/mix-patches dev 7e64d3a647ce (GPL terms and attribution in NOTICE and source headers). The new opt-in patch depends on picture upload, web session fallback, comment status and attribution. Existing defaults stand. Only the comment picker is widened. The existing RedditUploads entry and InsertPicturePatch form reader own dispatch. No second OkHttp registration, picture converter, submit hook or parser replacement. The extra parser branch requires the status patch’s hasNoErrors call and handles confirmed writes without a returned row.

A single-use in-memory draft link associates one video and poster with the selected account. Expired markers and account mismatches are rejected. Reattach after a failed submission only after checking the thread. Mix rich text sends the surrounding paragraphs as plain text. The web route and MP4 support depend on Reddit. No build, APK or runtime checks.

The following stages cover later Sync Up changes and source review.

## Stage 23 · Sync Up e75faf33470f

Compared the full tree against a08ec78101fe. Ported image pattern detection and the Expressive indicator. This new patch is opt-in to preserve the prior viewer defaults. Online checks remain off unless configured. Provider credentials use private settings and restore reminders. Restrict Google token exchange to its fixed endpoint and disable HTTP redirects. No online request tested. Both image features use one hidden viewer hook with separate flags. Settings use the existing SyncHooks.settle dispatcher. Preserve bundled assets and license byte for byte. No upstream release or package metadata adopted.

## Stage 24 · Shared hooks and source review

Compared the eight configured Git tips with watcher [issue 1](https://github.com/Siddanthh/sync-for-reddit-patches/issues/1) and the earlier December reviews. No changes to the watcher or accepted baselines. The four smaller repositories have no changed Java, Kotlin or XML blobs against the supplied snapshots. The other counts below include unrelated apps and moved files. They are review inputs, not missing feature counts.

| Source | Commit | Decision |
| --- | --- | --- |
| AfterSync | c57ce7473369 | Keep the shared renderer, centering option and settings. |
| SyncIt | d53b58a58592 | Keep existing integrations and wrapper. |
| SyncPatch | 9cc17aa4853c | Keep existing integrations and wrapper. |
| sazap10/sync-patches | db91688c4ee6 | Reuse direct behavior lookup for the toolbar guard and keep positioning specific to Target SDK 36. |
| IMXEren/Mix | 7e64d3a647ce | 67 changed source/resource paths. Retain profile links, account-scoped archive fallback, restrictions and existing opt-in native inline player. Add video comments only. Skip replacing the existing picture converter and unrelated gallery/post submission flow. |
| wchill/Patcheddit | c3834bd6bee4 | 108 paths. Keep the detached-sheet listener guard instead of adding another constructor guard. Keep the existing YouTube viewer, exact-ID history and random resolver. Exclude Boost and upstream updater changes. |
| TheLastWallaby | 78052b822efb | 33 paths. Preserve the shared live poster, bound span checks, comment batching, suggested sort cache, guarded restoration and queued profile scope. No duplicate Glide reload or replacement archive pipeline. |
| RashKash103/Sync Up | e75faf33470f | 599 paths. See Stage 23 and the decisions below. |

### Sync Up alternatives

* The distinct public names for automatic Imgur and Reddit recovery, Other discussions, posted comments, random navigation, fonts and setup correspond to the unified recovery, URL rewrite, PostedCommentPatch, bounded random resolver, font and setup implementations. Keep the shared account, attribution and preferences paths.
* Weekly subreddit stats already replace the retired online count. The video router preserves nested post/asset identity. The grey backdrop option keeps its existing spelling and default. Do not add duplicate options for those three.
* Retain CollapseSnapshot, recycled-holder checks in HiddenPreviews, media badge and MP4 duration caches, native AlbumPeek, shared GIF/viewer dispatch and bounded missing-media explanations. Keep native swipe choices, configurable PostMenu rows, explicit mature-content confirmation, guarded recording, and existing Expressive loading and preview styling. No second gallery fetcher, post-menu binder or media interceptor.
* The shared editor picker now transforms the intent once. A new comment can accept an MP4 after the optional Android picker runs. Picture posts, edits and messages retain their original filter. Parent lookups require an exact comment ID.
* The two toolbar guards used the same listener entry and could bypass positioning. One hidden dependency now checks the callback constructor marker, listener shape and available registers, then uses sazap10’s resolved behavior accessor. Either public option installs it. Only the SDK option enables the margin adjustment. Remove the superseded reflective helper.

### Audit scope

Run `python3 tools/audit_integration.py` with Python 3.9 or later. The scan found 278 declarations, 577 direct dependency edges and no cycle. It matched 152 literal titles to the inventory. The other five come from factories (ads, short links, Redgifs, login WebView and spoofing). The SSL string replacement is an external Morphe factory. No change to the previous 155 defaults. 150 of 157 inventory rows default on. Historical review CSVs remain snapshots.

The scanner reports 12 named fingerprints used from multiple declarations. Status precedes video confirmation. Other discussions rewrites the URL before the profile constructor guard. The browser handoff and synthetic URL rewrite act at different calls. Instagram, X and mirrored links use separate host predicates. Viewer failure handling and video routing use different decisions. Navigation feedback, profile chips, poll/body handling, sheet rows, report actions and startup handlers have distinct consumers. Retain those actions. This is a lexical check of explicit references. It cannot prove uniqueness in a target APK, resolve every factory or validate runtime ordering. The picker, settings, still-image and sheet collisions also required reading the actual injection sites.

### Phone checks still required

1. Compare picture-only and MP4 builds with the Android picker enabled and disabled. Check comments, nested replies, edits, messages, cancellation, an unsupported file, a restricted community, stale draft, account switch, expired session, refused write, timeout and confirmed write without a row. Refresh before retrying.
2. Exercise both viewer patches alone and together on small, tiled, transparent and recycled images. Check local labels, disabled online service, settings backup and missing-key recovery. No credentials or pictures were sent during review.
3. Check toolbar sort and overflow with SDK and toolbar patches separately and together. Verify anchored placement after rotation and normal bottom sheets. Recheck post menu rows, swipe gestures, hidden previews, collapse, GIFs, inline playback, gallery peeking, account changes during archive paging, restrictions and startup styles.
4. No build, APK fingerprint match, patched APK, phone, live Reddit or provider validation was performed. Source syntax and Git tree comparisons are not compilation or runtime verification.
