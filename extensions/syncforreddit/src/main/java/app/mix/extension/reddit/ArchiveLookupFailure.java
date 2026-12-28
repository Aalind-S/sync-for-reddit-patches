/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.mix.extension.reddit;

import java.io.IOException;

/** An unsuccessful archive response shared by automatic and manual ID lookups. */
public final class ArchiveLookupFailure extends IOException {
    static final int HTTP_TIMEOUT = 422;

    private final int statusCode;

    public ArchiveLookupFailure(int statusCode) {
        super(statusCode > 0 ? "Arctic Shift HTTP " + statusCode : "Invalid archive response");
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }

    public boolean isTimeout() {
        return statusCode == HTTP_TIMEOUT;
    }
}
