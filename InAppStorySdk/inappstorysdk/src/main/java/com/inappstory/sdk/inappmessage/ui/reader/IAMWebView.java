package com.inappstory.sdk.inappmessage.ui.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.inappstory.sdk.InAppStoryManager;
import com.inappstory.sdk.LoggerTags;
import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.core.UseIASCoreCallback;
import com.inappstory.sdk.core.api.IASDataSettingsHolder;
import com.inappstory.sdk.core.exceptions.NotImplementedMethodException;
import com.inappstory.sdk.core.ui.screens.IReaderSlideViewModel;
import com.inappstory.sdk.game.reader.SafeAreaInsets;
import com.inappstory.sdk.inappmessage.domain.reader.IAMReaderScrollState;
import com.inappstory.sdk.inappmessage.domain.reader.IIAMReaderSlideViewModel;
import com.inappstory.sdk.network.JsonParser;
import com.inappstory.sdk.stories.api.models.ContentIdWithIndex;
import com.inappstory.sdk.stories.ui.views.IASWebView;
import com.inappstory.sdk.stories.ui.views.IASWebViewClient;
import com.inappstory.sdk.stories.ui.views.IASWebViewPathConvert;
import com.inappstory.sdk.stories.ui.widgets.readerscreen.storiespager.ContentViewInteractor;
import com.inappstory.sdk.stories.utils.Observer;
import com.inappstory.sdk.utils.OnSwipeTouchListener;
import com.inappstory.sdk.utils.StringsUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class IAMWebView extends IASWebView implements ContentViewInteractor, Observer<IAMReaderScrollState> {
    private boolean clientIsSet = false;

    @Override
    public void slideViewModel(IReaderSlideViewModel slideViewModel) {
        if (slideViewModel instanceof IIAMReaderSlideViewModel) {
            this.slideViewModel = (IIAMReaderSlideViewModel) slideViewModel;
        }
    }

    @Override
    public void setClientVariables() {
        InAppStoryManager.useCore(new UseIASCoreCallback() {
            @Override
            public void use(@NonNull IASCore core) {
                Map<String, String> extraOptions = ((IASDataSettingsHolder) core.settingsAPI()).options();
                try {
                    String extraOptionsString = JsonParser.stringMapToEscapedJsonString(extraOptions);
                    loadUrl("javascript:window.set_sdk_client_variables('" +
                            StringsUtils.getEscapedString(StringsUtils.escapeSingleQuotes(extraOptionsString))
                            + "')");
                    logMethod("set_sdk_client_variables");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }

    public void slideInCache(String slideStatus) {
        String url = "javascript:window.slide_in_cache('" + slideStatus + "')";
        loadUrl(url);
        logMethod("slideInCache " + slideStatus);
    }

    public void sendInputResult(String id, String data) {
        data = data.replaceAll("\n", "<br>");
        String url = "javascript:story_send_text_input_result(\"" + id + "\", \"" + data + "\")";
        loadUrl(url);
        logMethod("sendInputResult " + id + " " + data);
    }

    private String oldEscape(String raw) {
        String escaped = raw
                .replaceAll("\"", "\\\\\"")
                .replaceAll("\n", " ")
                .replaceAll("\r", " ");
        return escaped;
    }

    public void showSlides(List<String> slides, String cardAppearance, int index, String config) {
        List<String> escapedSlides = new ArrayList<>();
        for (String slide : slides) {
            escapedSlides.add(oldEscape(slide));
        }
        String slideArray = "[\"" + TextUtils.join("\",\"", escapedSlides) + "\"]";
        String url = "javascript:window.show_slides(" + slideArray + ",\"" +
                StringsUtils.getEscapedString(StringsUtils.escapeSingleQuotes(cardAppearance))
                + "\", " + index + ", \"" +
                StringsUtils.getEscapedString(StringsUtils.escapeSingleQuotes(config)) + "\")";
        loadUrl(url);
        logMethod("showSlides " + slides.size());
    }


    private IIAMReaderSlideViewModel slideViewModel;

    public IAMWebView(
            @NonNull Context context
    ) {
        super(context.getApplicationContext());
    }

    public IAMWebView(
            @NonNull Context context,
            @Nullable AttributeSet attrs
    ) {
        super(context.getApplicationContext(), attrs);
    }

    public IAMWebView(
            @NonNull Context context,
            @Nullable AttributeSet attrs,
            int defStyleAttr
    ) {
        super(context.getApplicationContext(), attrs, defStyleAttr);
    }

    @Override
    protected void init() {
        super.init();
        swipeTouchListener = new OnSwipeTouchListener(getContext()) {
            @Override
            public void onSwipeUp() {
                swipeUp();
            }
        };
        setOnTouchListener(swipeTouchListener);
    }

    OnSwipeTouchListener swipeTouchListener;

    private void logMethod(String payload) {
        if (slideViewModel == null) return;
        ContentIdWithIndex contentIdWithIndex = slideViewModel.iamId();
        if (contentIdWithIndex != null)
            InAppStoryManager.showDLog(
                    LoggerTags.IAS_IAM_JS_CALL,
                    contentIdWithIndex.id() + " " + contentIdWithIndex.index() + " " + payload
            );
    }

    public SafeAreaInsets insets = new SafeAreaInsets();

    @Override
    public void loadSlide(String content) {
        if (slideViewModel == null) return;
        contentInScrollProcess(false);
        String newContent = setDir(content, getContext());
        newContent = setSafeArea(newContent, insets);
        newContent = IASWebViewPathConvert.convertFilePaths(
                getContext(), newContent
        );

        loadDataWithBaseURL(
                "https://ias.local/",
                newContent,
                "text/html; charset=utf-8",
                "UTF-8",
                null
        );
    }

    @Override
    public void replaceSlide(String newContent) {
        evaluateJavascript("(function(){show_slide(\"" + newContent + "\");})()", null);
        logMethod("show_slide");
    }


    @Override
    public void pauseSlide() {
        loadUrl("javascript:(function(){" +
                "if ('story_slide_pause' in window) " +
                "{" +
                " window.story_slide_pause(); " +
                "}" +
                "})()");

        logMethod("story_slide_pause");
    }

    @Override
    public void startSlide(IASCore core) {
        passOverscroll(true, true);
        loadUrl("javascript:(function(){" +
                "if ('story_slide_start' in window) " +
                "{" +
                " window.story_slide_start('{\"muted\": false}');" +
                "}" +
                "})()");
        logMethod("story_slide_start");
    }

    @Override
    public void resumeSlide() {
        loadUrl("javascript:(function() {" +
                "if ('story_slide_resume' in window) " +
                "{" +
                " window.story_slide_resume(); " +
                "}" +
                "})()");
        logMethod("story_slide_resume");
    }

    @Override
    public void restartSlide(IASCore core) {
        loadUrl("javascript:(function(){" +
                "if ('story_slide_restart' in window) " +
                "{" +
                " window.story_slide_restart('{\"muted\": false}');" +
                "}" +
                "})()");
        logMethod("story_slide_restart");
    }

    @Override
    public void stopSlide(boolean newPage) {
        String funAfterCheck = "story_slide_stop('{\"prepareForRestart\": false}'); ";
        loadUrl("javascript:(function(){" +
                "if ('story_slide_stop' in window) " +
                "{" +
                " window." + funAfterCheck +
                " }" +
                "})()");
        logMethod("story_slide_stop");
    }

    @Override
    public void swipeUp() {
        loadUrl("javascript:window.story_slide_swipe_up()");
        logMethod("story_slide_swipe_up");
    }

    @Override
    public void clearSlide(int index) {
        if (index < 0) return;
        evaluateJavascript("(function(){clear_slide(" + index + ");})()", null);
        logMethod("clear_slide " + index);
    }

    @Override
    public void loadJsApiResponse(String result, String cb) {
        evaluateJavascript(cb + "('" + StringsUtils.escapeSingleQuotes(result) + "');", null);
    }


    @Override
    public Context getActivityContext() {
        return null;
    }

    @Override
    public void changeSoundStatus(IASCore core) {
        if (((IASDataSettingsHolder) core.settingsAPI()).isSoundOn()) {
            loadUrl("javascript:(function(){story_slide_enable_audio();})()");
        } else {
            loadUrl("javascript:(function(){story_slide_disable_audio();})()");
        }
    }

    @Override
    public void cancelDialog(String id) {
        throw new NotImplementedMethodException();
    }

    @Override
    public void sendDialog(String id, String data) {
        throw new NotImplementedMethodException();
    }

    @Override
    public void destroyView() {
        super.destroyView();
    }

    @Override
    public float getCoordinate() {
        return 0;
    }

    @Override
    public void shareComplete(String stId, boolean success) {
        throw new NotImplementedMethodException();
    }

    @Override
    public void freezeUI() {
        throw new NotImplementedMethodException();
    }

    @Override
    public void unfreezeUI() {
        throw new NotImplementedMethodException();
    }


    @Override
    public void checkIfClientIsSet() {
        if (!clientIsSet) {
            if (slideViewModel == null) return;
            addJavascriptInterface(
                    new IAMReaderJavascriptInterface(slideViewModel),
                    "Android"
            );
            setWebViewClient(new IASWebViewClient(getContext()));
            setWebChromeClient(new WebChromeClient() {
                @Nullable
                @Override
                public Bitmap getDefaultVideoPoster() {
                    if (super.getDefaultVideoPoster() == null) {
                        Bitmap bmp = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888);
                        Canvas canvas = new Canvas(bmp);
                        canvas.drawColor(Color.WHITE);
                        return bmp;
                    } else {
                        return super.getDefaultVideoPoster();
                    }
                }

                @Override
                public void onProgressChanged(WebView view, int newProgress) {

                }

                @Override
                public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                    ContentIdWithIndex idWithIndex = slideViewModel.iamId();
                    if (idWithIndex != null) {
                        sendWebConsoleLog(
                                consoleMessage,
                                Integer.toString(idWithIndex.id()),
                                1,
                                idWithIndex.index()
                        );
                    }
                    InAppStoryManager.showDLog(
                            LoggerTags.IAS_IAM_CONSOLE,
                            consoleMessage.messageLevel().name() + ": "
                                    + consoleMessage.message() + " -- From line "
                                    + consoleMessage.lineNumber() + " of "
                                    + consoleMessage.sourceId()
                    );
                    return super.onConsoleMessage(consoleMessage);
                }
            });

        }
        clientIsSet = true;
    }

    @Override
    public void screenshotShare(String id) {
        evaluateJavascript("share_slide_screenshot(\"" + id + "\");", null);
        logMethod("share_slide_screenshot");
    }

    @Override
    public void goodsWidgetComplete(String widgetId) {
        throw new NotImplementedMethodException();
    }

    @Override
    public void onUpdate(IAMReaderScrollState newValue) {
        passOverscroll(newValue.passOverscroll(), newValue.passSwipeUpCallback());
        if (!newValue.verticalGestureEnabled()) {

            setOnTouchListener(null);
        } else {
            setOnTouchListener(swipeTouchListener);
        }
    }
}
