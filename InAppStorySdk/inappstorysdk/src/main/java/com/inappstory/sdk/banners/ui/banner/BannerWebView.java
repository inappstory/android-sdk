package com.inappstory.sdk.banners.ui.banner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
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
import com.inappstory.sdk.core.banners.BannerJavascriptInterface;
import com.inappstory.sdk.core.banners.IBannerViewModel;
import com.inappstory.sdk.core.ui.screens.IReaderSlideViewModel;
import com.inappstory.sdk.game.reader.SafeAreaInsets;
import com.inappstory.sdk.network.JsonParser;
import com.inappstory.sdk.stories.ui.views.IASWebView;
import com.inappstory.sdk.stories.ui.views.IASWebViewClient;
import com.inappstory.sdk.stories.ui.views.IASWebViewPathConvert;
import com.inappstory.sdk.stories.ui.widgets.readerscreen.storiespager.ContentViewInteractor;
import com.inappstory.sdk.utils.StringsUtils;

import java.util.Map;

public class BannerWebView extends IASWebView implements ContentViewInteractor {
    private boolean clientIsSet = false;

    public void setHost(BannerView host) {
        this.host = host;
    }

    private BannerView host;

    public BannerWebView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public BannerWebView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public BannerWebView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    GestureDetector gestureDetector;

    private void init(Context context) {
        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public void onLongPress(MotionEvent e) {
                if (host != null) host.pauseBanner();
                super.onLongPress(e);
            }
        });
        setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                gestureDetector.onTouchEvent(event);
                return onTouchEvent(event);
            }
        });
    }

    IBannerViewModel slideViewModel;

    private void logMethod(String payload) {
        if (slideViewModel == null || slideViewModel.contentIdAndType() == null) return;
        int contentIdWithIndex = slideViewModel.contentIdAndType().contentId;
        InAppStoryManager.showDLog(LoggerTags.IAS_BANNER_JS_CALL,
                contentIdWithIndex + " " + 0 + " " + payload);
    }

    @Override
    public boolean isNestedScrollingEnabled() {
        return false;
    }

    @Override
    public boolean startNestedScroll(int axes) {
        return false;
    }

    @Override
    public void stopNestedScroll() {
        return;
    }


    boolean touchSlider = false;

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

    @Override
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        boolean c = super.onInterceptTouchEvent(motionEvent);
        if (motionEvent.getAction() == MotionEvent.ACTION_UP || motionEvent.getAction() == MotionEvent.ACTION_CANCEL) {
            touchSlider = false;
            getParentForAccessibility().requestDisallowInterceptTouchEvent(false);
        }
        return c || touchSlider;
    }

    @Override
    public boolean onTouchEvent(MotionEvent motionEvent) {
        gestureDetector.onTouchEvent(motionEvent);
        boolean c = super.onTouchEvent(motionEvent);
        if (motionEvent.getAction() == MotionEvent.ACTION_UP) {
            if (host != null) host.resumeBanner();
        }
        return c;
    }


    public void sendInputResult(String id, String data) {
        data = data.replaceAll("\n", "<br>");
        String url = "javascript:story_send_text_input_result(\"" + id + "\", \"" + data + "\")";
        loadUrl(url);
        logMethod("sendInputResult " + id + " " + data);
    }

    @Override
    public void loadSlide(String content) {
        if (slideViewModel == null) return;
        String newContent = setDir(content, getContext());
        newContent = setSafeArea(newContent, new SafeAreaInsets());
        newContent = IASWebViewPathConvert.convertFilePaths(
                getContext(),
                newContent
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

    }

    @Override
    public void startSlide(IASCore core) {
        loadUrl("javascript:(function(){" +
                "if ('story_slide_start' in window) " +
                "{" +
                " window.story_slide_start('{\"muted\": true}');" +
                "}" +
                "})()");
        logMethod("story_slide_start");
    }

    public void autoSlideEnd() {
        loadUrl("javascript:(function(){" +
                "if ('story_slide_timer_end' in window) " +
                "{" +
                " window.story_slide_timer_end(); " +
                "}" +
                "})()");
        logMethod("story_slide_timer_end");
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
                " window.story_slide_restart('{\"muted\": true}');" +
                "}" +
                "})()");
        logMethod("story_slide_restart");
    }

    @Override
    public void stopSlide(boolean newPage) {
        loadUrl("javascript:(function(){" +
                "if ('story_slide_stop' in window) " +
                "{" +
                " window.story_slide_stop(); " +
                "}" +
                "})()");

        logMethod("story_slide_stop");
    }

    @Override
    public void swipeUp() {

    }

    @Override
    public void clearSlide(int index) {
        if (index < 0) return;
        evaluateJavascript("(function(){clear_slide(" + index + ");})()", null);
        logMethod("clear_slide " + index);
    }

    @Override
    public void loadJsApiResponse(String result, String cb) {
        evaluateJavascript(cb + "('" + result + "');", null);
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

    }

    @Override
    public void sendDialog(String id, String data) {

    }

    @Override
    public float getCoordinate() {
        return 0;
    }

    @Override
    public void shareComplete(String stId, boolean success) {

    }

    @Override
    public void freezeUI() {

    }

    @Override
    public void unfreezeUI() {

    }

    @Override
    public void checkIfClientIsSet() {
        if (!clientIsSet) {
            if (slideViewModel == null) return;
            addJavascriptInterface(
                    new BannerJavascriptInterface(slideViewModel),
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
                    if (slideViewModel.contentIdAndType() != null) {
                        int id = slideViewModel.contentIdAndType().contentId;
                        sendWebConsoleLog(
                                consoleMessage,
                                Integer.toString(id),
                                2,
                                0
                        );
                    }
                    InAppStoryManager.showDLog(
                            LoggerTags.IAS_BANNER_CONSOLE,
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

    }

    @Override
    public void goodsWidgetComplete(String widgetId) {

    }

    @Override
    public void slideViewModel(IReaderSlideViewModel slideViewModel) {
        this.slideViewModel = (IBannerViewModel) slideViewModel;
    }
}
