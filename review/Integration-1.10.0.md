# Integration checkpoint after Stage 21

## Stage 22 · Video comments

Adapted IMXEren/mix-patches dev 7e64d3a647ce (GPL terms and attribution in NOTICE and source headers). The new opt-in patch depends on picture upload, web session fallback, comment status and attribution. Existing defaults stand. Only the comment picker is widened. The existing RedditUploads entry and InsertPicturePatch form reader own dispatch. No second OkHttp registration, picture converter, submit hook or parser replacement. The extra parser branch requires the status patch’s hasNoErrors call and handles confirmed writes without a returned row.

A single-use in-memory draft link associates one video and poster with the selected account. Expired markers and account mismatches are rejected. Reattach after a failed submission only after checking the thread. Mix rich text sends the surrounding paragraphs as plain text. The web route and MP4 support depend on Reddit. No build, APK or runtime checks.

Pending at this checkpoint are the Sync Up dev delta since a08ec78101fe, alternate implementation review and final source audit.

## Stage 23 · Sync Up e75faf33470f

Compared the full tree against a08ec78101fe. Ported image pattern detection and the Expressive indicator. This new patch is opt-in to preserve the prior viewer defaults. Online checks remain off unless configured. Provider credentials use private settings and restore reminders. Restrict Google token exchange to its fixed endpoint and disable HTTP redirects. No online request tested. Both image features use one hidden viewer hook with separate flags. Settings use the existing SyncHooks.settle dispatcher. Preserve bundled assets and license byte for byte. No upstream release or package metadata adopted.
