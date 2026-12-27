# Integration checkpoint after Stage 21

## Stage 22 · Video comments

Adapted IMXEren/mix-patches dev 7e64d3a647ce (GPL terms and attribution in NOTICE and source headers). The new opt-in patch depends on picture upload, web session fallback, comment status and attribution. Existing defaults stand. Only the comment picker is widened. The existing RedditUploads entry and InsertPicturePatch form reader own dispatch. No second OkHttp registration, picture converter, submit hook or parser replacement. The extra parser branch requires the status patch’s hasNoErrors call and handles confirmed writes without a returned row.

A single-use in-memory draft link associates one video and poster with the selected account. Expired markers and account mismatches are rejected. Reattach after a failed submission only after checking the thread. Mix rich text sends the surrounding paragraphs as plain text. The web route and MP4 support depend on Reddit. No build, APK or runtime checks.

Pending at this checkpoint are the Sync Up dev delta since a08ec78101fe, alternate implementation review and final source audit.
