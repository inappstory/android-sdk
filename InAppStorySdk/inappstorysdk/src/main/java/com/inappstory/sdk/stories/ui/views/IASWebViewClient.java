package com.inappstory.sdk.stories.ui.views;

import android.content.Context;
import android.net.Uri;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.webkit.WebViewAssetLoader;

import com.inappstory.sdk.InAppStoryManager;
import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.stories.cache.FilesDownloader;
import com.inappstory.sdk.stories.cache.usecases.StoryVODResourceFileUseCase;
import com.inappstory.sdk.stories.cache.usecases.StoryVODResourceFileUseCaseResult;
import com.inappstory.sdk.stories.cache.vod.ContentRange;
import com.inappstory.sdk.stories.cache.vod.VODCacheJournalItem;
import com.inappstory.sdk.utils.StringsUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class IASWebViewClient extends WebViewClient {

    public Set<String> allowedPaths = new HashSet<>();

    // Домен для WebViewAssetLoader.
    // В HTML нужно будет использовать https://ias.local/ вместо file:// или http://file-assets
    private static final String ASSET_DOMAIN = "ias.local";

    private final WebViewAssetLoader assetLoader;

    public IASWebViewClient(@NonNull Context context) {
        Context appContext = context.getApplicationContext();

        this.assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(ASSET_DOMAIN)
                .addPathHandler("/ias/", new IasLocalPathHandler(appContext))
                .build();
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(@NonNull WebView view, @NonNull WebResourceRequest request) {
        String url = request.getUrl().toString();

        try {
            if (url.contains("vod-asset/")) {
                WebResourceResponse vodResponse = parseVODRequest(request);
                if (vodResponse != null) {
                    return vodResponse;
                }
            }

            WebResourceResponse assetResponse = assetLoader.shouldInterceptRequest(request.getUrl());
            if (assetResponse != null) {
                return assetResponse;
            }

            WebResourceResponse legacyResponse = getChangedResponse(url, view.getContext());
            if (legacyResponse != null) {
                return legacyResponse;
            }

        } catch (Exception e) {
            InAppStoryManager.handleException(e);
        }

        return super.shouldInterceptRequest(view, request);
    }

    private class IasLocalPathHandler implements WebViewAssetLoader.PathHandler {
        private final Context context;

        private final String filesDirIasPrefix;
        private final String cacheDirIasPrefix;

        IasLocalPathHandler(Context context) {
            this.context = context;
            this.filesDirIasPrefix = context.getFilesDir().getAbsolutePath() + "/ias/";
            this.cacheDirIasPrefix = context.getCacheDir().getAbsolutePath() + "/ias/";
        }

        @Override
        public WebResourceResponse handle(@NonNull String path) {
            String diskRelativePath = "ias/" + path;
            File filesDirFile = new File(context.getFilesDir(), diskRelativePath);
            if (filesDirFile.getAbsolutePath().startsWith(context.getFilesDir().getAbsolutePath() + "/ias/")
                    && filesDirFile.exists()) {
                return createFileResponse(filesDirFile);
            }

            File cacheDirFile = new File(context.getCacheDir(), diskRelativePath);
            if (cacheDirFile.getAbsolutePath().startsWith(context.getCacheDir().getAbsolutePath() + "/ias/")
                    && cacheDirFile.exists()) {
                return createFileResponse(cacheDirFile);
            }

            for (String allowedPath : allowedPaths) {
                if (path.endsWith(allowedPath) || allowedPath.endsWith(path)) {
                    File allowedFile = new File(allowedPath);
                    if (allowedFile.exists()) {
                        return createFileResponse(allowedFile);
                    }
                }
            }

            if (path.length() > 1) {
                String potentialUrl = path.substring(1);
                if (android.webkit.URLUtil.isValidUrl(potentialUrl)) {
                    File cachedFile = getCachedFile(FilesDownloader
                            .deleteQueryArgumentsFromUrlOld(potentialUrl, true));
                    if (cachedFile != null && cachedFile.exists()) {
                        return createFileResponse(cachedFile);
                    }
                }
            }

            return null;
        }
    }

    private static final SimpleDateFormat GMT_FORMATTER = new SimpleDateFormat("E, dd MMM yyyy kk:mm:ss", Locale.US);

    private WebResourceResponse parseVODRequest(WebResourceRequest request) {
        String url = request.getUrl().toString();
        String vodAsset = "vod-asset/";
        int indexOf = url.indexOf(vodAsset);

        if (indexOf > -1) {
            if (request.getMethod().equalsIgnoreCase("OPTIONS")) {
                Map<String, String> headers = new HashMap<>();
                headers.put("Connection", "close");
                headers.put("Content-Type", "text/plain");
                headers.put("Date", GMT_FORMATTER.format(new Date()) + " GMT");
                headers.put("Access-Control-Allow-Origin", "*");
                headers.put("Access-Control-Allow-Methods", "GET, POST, DELETE, PUT, OPTIONS");
                headers.put("Access-Control-Max-Age", "600");
                headers.put("Access-Control-Allow-Credentials", "true");
                headers.put("Access-Control-Allow-Headers", "accept, authorization, Content-Type, range");
                headers.put("Via", "1.1 vegur");

                return new WebResourceResponse("text/plain", "UTF-8", 200, "OK", headers, null);
            }

            String key = url.substring(indexOf + vodAsset.length());
            String rangeHeader = request.getRequestHeaders().get("range");
            return getWebResourceResponse(rangeHeader, key);
        }
        return null;
    }

    private WebResourceResponse getWebResourceResponse(String rangeHeader, String uniqueKey) {
        InAppStoryManager manager = InAppStoryManager.getInstance();
        if (manager == null) return null;

        IASCore core = manager.iasCore();
        VODCacheJournalItem item = core.contentLoader().filesDownloadManager().getVodCacheJournal().getItem(uniqueKey);
        if (item == null) return null;

        ContentRange range;
        if (rangeHeader != null) {
            range = StringsUtils.getRange(rangeHeader, item.getFullSize());
        } else {
            range = new ContentRange(0, item.getFullSize(), item.getFullSize());
        }

        try {
            StoryVODResourceFileUseCaseResult res = new StoryVODResourceFileUseCase(
                    core,
                    item.getUrl(),
                    uniqueKey,
                    range.start(),
                    range.end()
            ).getFile();

            if (res == null) return null;

            File file = res.file();
            range = res.range();

            String mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    MimeTypeMap.getFileExtensionFromUrl(item.getUrl())
            );
            if (mimeType == null || mimeType.isEmpty()) {
                mimeType = "application/octet-stream";
            }

            WebResourceResponse response = new WebResourceResponse(
                    mimeType,
                    null, // Для бинарных данных кодировку лучше указывать null
                    new FileInputStream(file)
            );

            response.setStatusCodeAndReasonPhrase(206, "Partial Content");

            Map<String, String> newHeaders = new HashMap<>();
            if (res.cached()) {
                newHeaders.put("X-VOD-From-Cache", "true");
            }
            newHeaders.put("Access-Control-Allow-Origin", "*");
            newHeaders.put("Content-Range", "bytes=" + range.start() + "-" + range.end() + "/" + range.length());
            newHeaders.put("Content-Length", String.valueOf(range.length()));
            newHeaders.put("Content-Type", mimeType);

            response.setResponseHeaders(newHeaders);
            return response;

        } catch (Exception e) {
            InAppStoryManager.handleException(e);
            return null;
        }
    }

    // ============================================================================
    // Legacy / Helper Methods
    // ============================================================================

    private File getCachedFile(String key) {
        InAppStoryManager manager = InAppStoryManager.getInstance();
        if (manager == null) return null;
        IASCore core = manager.iasCore();
        try {
            return core.contentLoader().getCommonCache().getFullFile(key);
        } catch (Exception e) {
            core.exceptionManager().createExceptionLog(e);
            return null;
        }
    }

    private WebResourceResponse getChangedResponse(String url, Context context) throws FileNotFoundException {
        File file = getFileByUrl(url, context);
        if (file != null && file.exists()) {
            return createFileResponse(file);
        }
        return null;
    }

    private File getFileByUrl(String url, Context context) {
        String filePath = null;
        File file = null;

        if (url.startsWith("http://file-assets")) {
            filePath = Uri.parse(url.replace("http://file-assets", "file://")).getPath();
        } else if (url.startsWith("file://")) {
            filePath = Uri.parse(url).getPath();
        }

        if (filePath != null) {
            if (allowedPaths.contains(filePath)) {
                file = new File(filePath);
            } else if (filePath.startsWith(context.getFilesDir().getAbsolutePath() + "/ias/") ||
                    filePath.startsWith(context.getCacheDir().getAbsolutePath() + "/ias/")) {
                file = new File(filePath);
            } else {
                return null;
            }
        } else if (!url.startsWith("data:") && android.webkit.URLUtil.isValidUrl(url)) {
            file = getCachedFile(FilesDownloader.deleteQueryArgumentsFromUrlOld(url, true));
        }

        return file;
    }

    private WebResourceResponse createFileResponse(File file) {
        try {
            String mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    MimeTypeMap.getFileExtensionFromUrl(file.getAbsolutePath())
            );
            if (mimeType == null || mimeType.isEmpty()) {
                mimeType = "application/octet-stream";
            }

            WebResourceResponse response = new WebResourceResponse(
                    mimeType,
                    null, // null для бинарных данных
                    new FileInputStream(file)
            );

            Map<String, String> headers = new HashMap<>();
            headers.put("Access-Control-Allow-Origin", "*");
            response.setResponseHeaders(headers);

            return response;
        } catch (FileNotFoundException e) {
            return null;
        } catch (Exception e) {
            InAppStoryManager.handleException(e);
            return null;
        }
    }
}