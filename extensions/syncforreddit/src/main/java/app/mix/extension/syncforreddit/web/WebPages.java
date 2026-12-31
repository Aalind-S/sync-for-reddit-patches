/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.mix.extension.syncforreddit.web;

import java.io.IOException;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

/** Reads the website's own pages, for details Reddit's API leaves out. */
public final class WebPages {
    private WebPages() {
    }

    /** Another API path for the original request's account, or null when Reddit does not answer it. */
    public static String api(Request request, String path, String query) throws IOException {
        HttpUrl url = request.url().newBuilder().encodedPath(path).query(query).build();
        try (Response response = WebSessionPreparation.COOKIE_CLIENT.newCall(request.newBuilder().url(url)
                .removeHeader("If-None-Match").removeHeader("If-Modified-Since").build()).execute()) {
            return response.code() == 200 && response.body() != null ? response.body().string() : null;
        }
    }
}
