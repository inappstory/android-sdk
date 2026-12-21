package com.inappstory.sdk.stories.utils;


import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.core.api.IASCallbackType;
import com.inappstory.sdk.core.api.IASDataSettingsHolder;
import com.inappstory.sdk.core.api.IASStatisticStoriesV1;
import com.inappstory.sdk.core.api.UseIASCallback;
import com.inappstory.sdk.core.api.impl.IASSettingsImpl;
import com.inappstory.sdk.core.data.models.UniqueSessionParameters;
import com.inappstory.sdk.core.utils.ConnectionCheck;
import com.inappstory.sdk.core.utils.ConnectionCheckCallback;
import com.inappstory.sdk.network.callbacks.NetworkCallback;
import com.inappstory.sdk.network.fileupload.FilePart;
import com.inappstory.sdk.network.models.RequestLocalParameters;
import com.inappstory.sdk.network.models.Response;
import com.inappstory.sdk.stories.api.models.CachedSessionData;
import com.inappstory.sdk.stories.api.models.SessionRequestFields;
import com.inappstory.sdk.core.network.content.models.SessionResponse;
import com.inappstory.sdk.stories.api.models.StatisticSendObject;
import com.inappstory.sdk.stories.api.models.callbacks.OpenSessionCallback;
import com.inappstory.sdk.stories.api.models.callbacks.OpenSessionCallbackWithUID;
import com.inappstory.sdk.stories.callbacks.SessionIsOpenedCallback;
import com.inappstory.sdk.stories.outercallbacks.common.errors.ErrorCallback;
import com.inappstory.sdk.stories.statistic.GetStatisticV1Callback;
import com.inappstory.sdk.ugc.extinterfaces.IOpenSessionCallback;
import com.inappstory.sdk.utils.ISessionHolder;

import java.io.File;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SessionManager {
    private final IASCore core;

    public SessionManager(IASCore core) {
        this.core = core;
        sessionHolder = new SessionHolder(core);
    }

    public void useOrOpenSession(OpenSessionCallback callback) {
        checkOpenStatistic(callback, false);
    }

    public void useOrOpenSession(OpenSessionCallback callback, boolean errorIfCachedDataIsDifferent) {
        checkOpenStatistic(callback, errorIfCachedDataIsDifferent);
    }


    public void addStaticOpenSessionCallback(IOpenSessionCallback callback) {
        synchronized (openProcessLock) {
            staticCallbacks.add(callback);
        }
    }


    private final ISessionHolder sessionHolder;

    public ISessionHolder getSession() {
        return sessionHolder;
    }

    public void checkOpenStatistic(
            final OpenSessionCallback callback,
            final boolean errorIfCachedDataIsDifferent
    ) {
        final boolean checkOpen;
        synchronized (openProcessLock) {
            checkOpen = openProcess;
        }
        final IASDataSettingsHolder settingsHolder = ((IASDataSettingsHolder) core.settingsAPI());
        new ConnectionCheck().check(core.appContext(), new ConnectionCheckCallback(core) {
            @Override
            public void success() {
                String session = settingsHolder.sessionIdOrEmpty();
                if (session.isEmpty() || checkOpen) {
                    openSession(callback);
                } else {
                    CachedSessionData sessionData = settingsHolder.sessionData();
                    if (sessionData != null) {
                        if (
                                !Objects.equals(sessionData.userId, settingsHolder.userId())
                                        ||
                                        !Objects.equals(sessionData.locale, settingsHolder.lang().toLanguageTag())
                        ) {
                            if (errorIfCachedDataIsDifferent) callback.onError();
                            final IASDataSettingsHolder dataSettingsHolder = (IASDataSettingsHolder) core.settingsAPI();
                            final String deviceId = dataSettingsHolder.deviceId();
                            UniqueSessionParameters currentSessionParameters = dataSettingsHolder.sessionParameters();
                            core.settingsAPI().refreshSession(
                                    sessionData.userId,
                                    deviceId,
                                    sessionData.locale != null ? Locale.forLanguageTag(sessionData.locale) : Locale.getDefault(),
                                    currentSessionParameters.sendStatistic(),
                                    currentSessionParameters.anonymous()
                            );
                            return;
                        }
                    }
                    callback.onSuccess(
                            new RequestLocalParameters()
                                    .sessionId(session)
                                    .userId(settingsHolder.userId())
                                    .sendStatistic(settingsHolder.sendStatistic())
                                    .anonymous(settingsHolder.anonymous())
                                    .locale(settingsHolder.lang())
                    );
                }
            }

            @Override
            protected void error() {
                if (callback != null)
                    callback.onError();
            }
        });
    }


    public boolean openProcess = false;

    public final Object openProcessLock = new Object();
    public ArrayList<OpenSessionCallback> callbacks = new ArrayList<>();
    public ArrayList<IOpenSessionCallback> staticCallbacks = new ArrayList<>();

    private void saveSession(final SessionResponse response) {
        if (response == null || response.session == null) return;
        IASDataSettingsHolder settingsHolder = ((IASDataSettingsHolder) core.settingsAPI());
        boolean isSendStatistic = settingsHolder.sendStatistic() && !settingsHolder.anonymous();
        core.statistic().storiesV2().disabled(
                !response.isAllowStatV2, !isSendStatistic
        );
        core.statistic().profiling().disabled(
                !response.isAllowProfiling, !isSendStatistic
        );
        core.statistic().exceptions().disabled(
                !response.isAllowCrash, !isSendStatistic
        );
        core.statistic().iamV1().disabled(
                !(response.isAllowStatV1 ||
                        response.isAllowStatV2
                ),
                !isSendStatistic
        );
        core.statistic().bannersV1().disabled(!(response.isAllowStatV1 ||
                        response.isAllowStatV2
                ),
                !isSendStatistic
        );
        ((IASSettingsImpl) core.settingsAPI()).sessionPlaceholders(response.placeholders);
        ((IASSettingsImpl) core.settingsAPI()).sessionImagePlaceholders(response.imagePlaceholders);
    }

    private void sessionIsSaved(final SessionResponse response) {
        final IASDataSettingsHolder settingsHolder = ((IASDataSettingsHolder) core.settingsAPI());
        final RequestLocalParameters rlp = new RequestLocalParameters()
                .sessionId(response.session.id)
                .userId(settingsHolder.userId())
                .sendStatistic(settingsHolder.sendStatistic())
                .anonymous(settingsHolder.anonymous())
                .locale(settingsHolder.lang());
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                final IASDataSettingsHolder settingsHolder = ((IASDataSettingsHolder) core.settingsAPI());
                synchronized (openProcessLock) {
                    openProcess = false;
                    for (OpenSessionCallback localCallback : callbacks)
                        if (localCallback != null)
                            localCallback.onSuccess(rlp);
                    callbacks.clear();
                }

            }
        });
        core.statistic().storiesV1(new GetStatisticV1Callback() {
            @Override
            public void get(@NonNull IASStatisticStoriesV1 manager) {
                manager.restartSchedule();
            }
        });
        core.assetsHolder().setAssets(response.sessionAssets);
        core.assetsHolder().downloadAssets();
    }

    public void openStatisticSuccess(SessionResponse response) {
        sessionIsSaved(response);
    }

    private final String[] FEATURES_ARRAY = {
            "animation",
            "data",
            "deeplink",
            "placeholder",
            "webp",
            "resetTimers",
            "gameReader",
            "swipeUpItems",
            "sendApi",
            "imgPlaceholder",
            "assets",
            "vod",
            "closeStoryApi",
            "slideTimerEndApi",
            "multislideIam",
            "productCart",
            "scrollview",
            "textInputApi",
            "fullScreenStory"
    };

    private final String FEATURES =
            TextUtils.join(",", FEATURES_ARRAY);

    private final String SESSION_FIELDS = TextUtils.join(",", new String[]{
            SessionRequestFields.session,
            SessionRequestFields.previewAspectRatio,
            SessionRequestFields.isAllowProfiling,
            SessionRequestFields.isAllowStatV1,
            SessionRequestFields.isAllowStatV2,
            SessionRequestFields.isAllowCrash,
            SessionRequestFields.debugSessionKey,
            SessionRequestFields.isAllowUgc,
            SessionRequestFields.placeholders,
            SessionRequestFields.preloadGame,
            SessionRequestFields.imagePlaceholders,
            SessionRequestFields.layoutUpdatedAt,
            SessionRequestFields.layoutCachePrefix
    });
    private final String SESSION_EXPAND = TextUtils.join(",", new String[]{
            SessionRequestFields.sessionAssets
    });

    private void replaceOrAddCallback(OpenSessionCallback callback) {
        if (callback == null) return;
        if (callback instanceof OpenSessionCallbackWithUID) {
            String newUid = ((OpenSessionCallbackWithUID) callback).getUID();
            if (newUid != null) {
                for (int i = 0; i < callbacks.size(); i++) {
                    if (callbacks.get(i) instanceof OpenSessionCallbackWithUID) {
                        if (Objects.equals(newUid, ((OpenSessionCallbackWithUID) callbacks.get(i)).
                                getUID())) {
                            callbacks.set(i, callback);
                            return;
                        }
                    }
                }
            }
        }
        callbacks.add(callback);
    }

    public void openSession(final OpenSessionCallback callback) {
        synchronized (openProcessLock) {
            if (openProcess) {
                replaceOrAddCallback(callback);
                return;
            }
        }
        synchronized (openProcessLock) {
            callbacks.clear();
            openProcess = true;
            if (callback != null)
                callbacks.add(callback);
        }
        openSessionInner();
    }

    @SuppressLint("HardwareIds")
    private void openSessionInner() {
        if (core.network().getBaseUrl() == null) {
            synchronized (openProcessLock) {
                openProcess = false;
            }
            return;
        }

        Context context = core.appContext();
        final String platform = "android";
        final IASDataSettingsHolder dataSettingsHolder = (IASDataSettingsHolder) core.settingsAPI();
        final String deviceId = dataSettingsHolder.deviceId();
        final String model = Build.MODEL;
        final String manufacturer = Build.MANUFACTURER;
        final String brand = Build.BRAND;
        final String screenWidth = Integer.toString(Sizes.getScreenSize(context).x);
        final String screenHeight = Integer.toString(Sizes.getScreenSize(context).y);
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        final String screenDpi = Float.toString(metrics.density * 160f);
        final String osVersion = Build.VERSION.CODENAME;
        final String osSdkVersion = Integer.toString(Build.VERSION.SDK_INT);
        final String appPackageId = context.getPackageName();
        PackageInfo pInfo = null;
        try {
            pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            core.exceptionManager().createExceptionLog(e);
        }
        final String appVersion = (pInfo != null ? pInfo.versionName : "");
        final String appBuild = (pInfo != null ? Integer.toString(pInfo.versionCode) : "");

        final String oldDebugKey = core.sharedPreferencesAPI().getString(SESSION_DEBUG_KEY);
        new ConnectionCheck().check(
                context,
                new ConnectionCheckCallback(core) {
                    @Override
                    public void success() {
                        final String sessionOpenUID = core.statistic().profiling().addTask("api_session_open");
                        final UniqueSessionParameters initialSessionParameters = dataSettingsHolder.sessionParameters();
                        core.network().enqueue(
                                core.network().getApi().sessionOpen(
                                        SESSION_FIELDS,
                                        SESSION_EXPAND,
                                        FEATURES,
                                        platform,
                                        initialSessionParameters.anonymous() ? null : deviceId,
                                        model,
                                        manufacturer,
                                        brand,
                                        screenWidth,
                                        screenHeight,
                                        screenDpi,
                                        osVersion,
                                        osSdkVersion,
                                        appPackageId,
                                        appVersion,
                                        appBuild,
                                        initialSessionParameters.anonymous(),
                                        initialSessionParameters.userId(),
                                        initialSessionParameters.userSign(),
                                        oldDebugKey,
                                        initialSessionParameters.userId()
                                ),
                                new NetworkCallback<SessionResponse>() {
                                    @Override
                                    public void onSuccess(SessionResponse response) {
                                        String currentSession = dataSettingsHolder.sessionIdOrEmpty();
                                        if (reOpenSessionIfSettingsWereChanged(initialSessionParameters)) {
                                            return;
                                        }
                                        core.statistic().profiling().setReady(sessionOpenUID);
                                        core.callbacksAPI().useCallback(
                                                IASCallbackType.SESSION_IS_OPENED,
                                                new UseIASCallback<SessionIsOpenedCallback>() {
                                                    @Override
                                                    public void use(@NonNull SessionIsOpenedCallback callback) {
                                                        callback.isOpened();
                                                    }
                                                }
                                        );
                                        //
                                        CachedSessionData cachedSessionData = new CachedSessionData();
                                        cachedSessionData.userId = initialSessionParameters.userId();
                                        cachedSessionData.locale = initialSessionParameters.locale();
                                        cachedSessionData.preloadGames = response.preloadGame;
                                        cachedSessionData.placeholders = response.placeholders;
                                        cachedSessionData.previewAspectRatio = response.getPreviewAspectRatio();
                                        cachedSessionData.isAllowUGC = response.isAllowUgc;
                                        cachedSessionData.sessionId = response.session.id;
                                        cachedSessionData.layoutUpdatedAt = Integer.toString(response.layoutUpdatedAt);
                                        cachedSessionData.layoutCachePrefix = response.layoutCachePrefix;
                                        cachedSessionData.isGameReaderDefaultFullscreen = response.isGameReaderDefaultFullscreen;
                                        cachedSessionData.anonymous = initialSessionParameters.anonymous();
                                        cachedSessionData.testKey = core.projectSettingsAPI().testKey();
                                        cachedSessionData.token = core.projectSettingsAPI().apiKey();
                                        cachedSessionData.tags =
                                                TextUtils.join(",", dataSettingsHolder.tags());
                                        boolean isSendStatistic = dataSettingsHolder.sendStatistic() && !dataSettingsHolder.anonymous();
                                        ((IASSettingsImpl) dataSettingsHolder).sessionData(cachedSessionData);
                                        core.statistic().changeSession(cachedSessionData, !(isSendStatistic && response.isAllowStatV1));
                                        if (response.preloadGame)
                                            core.contentPreload().restartGamePreloader();
                                        saveSession(response);
                                        if (response.debugSessionKey != null) {
                                            String debugKeyToSend = oldDebugKey != null ? oldDebugKey : response.debugSessionKey;
                                            sendDebugLog(debugKeyToSend);
                                            core.sharedPreferencesAPI().saveString(
                                                    SESSION_DEBUG_KEY,
                                                    response.debugSessionKey
                                            );
                                        }
                                        openStatisticSuccess(response);
                                        core.layoutHolder().loadLocalLayout();
                                        core.inAppStoryService()
                                                .getListReaderConnector().sessionIsOpened(currentSession);

                                    }

                                    @Override
                                    public Type getType() {
                                        return SessionResponse.class;
                                    }


                                    @Override
                                    public void errorDefault(String message) {
                                        core.statistic().profiling().setReady(sessionOpenUID);
                                        core.callbacksAPI().useCallback(IASCallbackType.ERROR,
                                                new UseIASCallback<ErrorCallback>() {
                                                    @Override
                                                    public void use(@NonNull ErrorCallback callback) {
                                                        callback.sessionError();
                                                    }
                                                }
                                        );
                                        final List<OpenSessionCallback> localCallbacks = new ArrayList<>();
                                        final List<IOpenSessionCallback> localStaticCallbacks = new ArrayList<>();
                                        synchronized (openProcessLock) {
                                            openProcess = false;
                                            localCallbacks.addAll(callbacks);
                                            callbacks.clear();
                                            localStaticCallbacks.addAll(staticCallbacks);
                                        }
                                        new Handler(Looper.getMainLooper()).post(new Runnable() {
                                            @Override
                                            public void run() {
                                                for (OpenSessionCallback localCallback : localCallbacks)
                                                    if (localCallback != null)
                                                        localCallback.onError();
                                                for (IOpenSessionCallback localCallback : localStaticCallbacks)
                                                    if (localCallback != null)
                                                        localCallback.onError();
                                            }
                                        });
                                    }
                                }
                        );

                    }

                    @Override
                    protected void error() {
                        super.error();
                        synchronized (openProcessLock) {
                            openProcess = false;
                        }
                    }
                }
        );

    }

    private final String SESSION_DEBUG_KEY = "SESSION_DEBUG_KEY";

    private void sendDebugLog(String debugKey) {
        final List<FilePart> fileParts = getFiles();

        logExecutor.submit(new Runnable() {
            @Override
            public void run() {
                for (FilePart filePart : fileParts) {
                    Response response = core.network().execute(
                            core.network().getApi().debugLog(debugKey, filePart));
                    if (response.code < 300) {
                        (new File(filePart.filePath())).delete();
                    }
                }
            }
        });

    }

    private final Set<String> usedLogFiles = new HashSet<>();

    private @NonNull List<FilePart> getFiles() {
        prepareLogFiles();
        List<String> filePaths = core.logSaver().getFiles();
        List<FilePart> fileParts = new ArrayList<>();

        for (String filePath : filePaths) {
            if (usedLogFiles.contains(filePath)) continue;
            usedLogFiles.add(filePath);
            fileParts.add(new FilePart("file", filePath));
        }
        return fileParts;
    }

    private void prepareLogFiles() {
        core.logSaver().prepareFiles();
    }

    ExecutorService logExecutor = Executors.newSingleThreadExecutor();

    private boolean reOpenSessionIfSettingsWereChanged(UniqueSessionParameters initialSessionParameters) {
        final IASDataSettingsHolder dataSettingsHolder = (IASDataSettingsHolder) core.settingsAPI();
        final String deviceId = dataSettingsHolder.deviceId();
        UniqueSessionParameters currentSessionParameters = dataSettingsHolder.sessionParameters();
        String currentSession = dataSettingsHolder.sessionIdOrEmpty();
        if (!Objects.equals(currentSessionParameters, initialSessionParameters)) {
            closeSession(
                    initialSessionParameters.anonymous(),
                    initialSessionParameters.sendStatistic(),
                    true,
                    initialSessionParameters.locale(),
                    initialSessionParameters.userId(),
                    initialSessionParameters.anonymous() ? null : deviceId,
                    currentSession
            );
            openSessionInner();
            return true;
        }
        return false;
    }

    private void clearCaches() {
        core.storiesListVMHolder().clear();
        core.contentLoader().clearGames();
        core.contentLoader().clearIamWereLoadedStatuses();
    }

    public void closeSession(
            final boolean anonymous,
            final boolean sendStatistic,
            final boolean changeSessionSettings,
            final String oldLang,
            final String oldUserId,
            final String oldDeviceId,
            final String oldSessionId
    ) {
        if (oldSessionId == null) return;
        clearCaches();
        if (sendStatistic && !anonymous) {
            core.statistic().storiesV1(oldSessionId, new GetStatisticV1Callback() {
                @Override
                public void get(@NonNull IASStatisticStoriesV1 manager) {
                    List<List<Object>> stat = new ArrayList<>(manager.extractCurrentStatistic());
                    final String sessionCloseUID =
                            core.statistic().profiling().addTask("api_session_close");
                    core.network().enqueue(
                            core.network().getApi().sessionClose(
                                    new StatisticSendObject(
                                            oldSessionId,
                                            stat
                                    ),
                                    oldUserId,
                                    oldDeviceId,
                                    oldLang,
                                    oldSessionId
                            ),
                            new NetworkCallback<SessionResponse>() {
                                @Override
                                public void onSuccess(SessionResponse response) {
                                    core.statistic().profiling().setReady(sessionCloseUID, true);
                                    if (changeSessionSettings) {
                                        core.widgetViewModels().bannerPlaceViewModels().reloadSession();
                                        core.inAppStoryService().getListReaderConnector().userIdChanged();
                                    }
                                }

                                @Override
                                public Type getType() {
                                    return SessionResponse.class;
                                }

                                @Override
                                public void errorDefault(String message) {
                                    core.statistic().profiling().setReady(sessionCloseUID);
                                    if (changeSessionSettings) {
                                        core.inAppStoryService().getListReaderConnector().userIdChanged();
                                        core.widgetViewModels().bannerPlaceViewModels().reloadSession();
                                    }
                                }
                            }
                    );
                }
            });
            core.statistic().clearSession(oldSessionId);
        } else {
            core.statistic().clearSession(oldSessionId);
            if (changeSessionSettings) {
                core.inAppStoryService().getListReaderConnector().userIdChanged();
            }
        }
    }

}
