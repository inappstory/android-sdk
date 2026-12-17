package com.inappstory.sdk.stories.ui.views;

import android.content.Context;

public class IASWebViewPathConvert {
    public static String convertFilePaths(Context context, String html) {
        if (html == null) return null;

        String filesDirPrefix = "file://" + context.getFilesDir().getAbsolutePath() + "/ias/";
        String cacheDirPrefix = "file://" + context.getCacheDir().getAbsolutePath() + "/ias/";

        String fileAssetsPrefix = "http://file-assets/ias/";

        String securePrefix = "https://ias.local/ias/";

        String sanitized = html.replace(filesDirPrefix, securePrefix);
        sanitized = sanitized.replace(cacheDirPrefix, securePrefix);
        sanitized = sanitized.replace(fileAssetsPrefix, securePrefix);

        return sanitized;
    }
}
