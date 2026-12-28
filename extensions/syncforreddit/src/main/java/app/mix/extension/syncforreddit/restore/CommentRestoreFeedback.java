/*
 * Copyright 2026 IMXEren, wchill.
 * https://gitlab.com/IMXEren/mix-patches
 * https://github.com/wchill/patcheddit
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.mix.extension.syncforreddit.restore;

import java.io.IOException;
import java.net.SocketTimeoutException;

import app.mix.extension.reddit.ArchiveLookupFailure;

final class CommentRestoreFeedback {
    private CommentRestoreFeedback() {
    }

    static final class NoArchiveCopy extends IOException {
        NoArchiveCopy() {
            super("No usable archived comment");
        }
    }

    static String message(Exception failure) {
        if (failure instanceof NoArchiveCopy) {
            return "The archive has no usable copy of this comment.";
        }
        if (failure instanceof ArchiveLookupFailure) {
            ArchiveLookupFailure lookup = (ArchiveLookupFailure) failure;
            int statusCode = lookup.statusCode();
            if (statusCode == 429) return "Arctic Shift rate-limited. Try again later.";
            if (lookup.isTimeout()) return "Arctic Shift timed out. Try again later.";
            if (statusCode > 0) {
                return "Arctic Shift lookup failed (HTTP " + statusCode + "). Try again later.";
            }
        }
        if (failure instanceof SocketTimeoutException) return "Arctic Shift timed out. Try again later.";
        return "Arctic Shift lookup failed. Try again later.";
    }
}
