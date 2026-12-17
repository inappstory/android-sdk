package com.inappstory.sdk;

public class LoggerTags {
    public final static String IAS_ERROR_TAG = "IAS_SDK_Error";
    public final static String IAS_WARN_TAG = "IAS_SDK_Warn";
    public final static String IAS_STORY_JS = "IAS_SDK_GetJS_Story";
    public final static String IAS_STORY_JS_CALL = "IAS_SDK_CallJS_Story";
    public final static String IAS_STORY_CONSOLE = "IAS_SDK_Console_Story";
    public final static String IAS_GAME_LOADING = "IAS_SDK_Game_Loading";
    public final static String IAS_GAME_JS = "IAS_SDK_GetJS_Game";
    public final static String IAS_GAME_JS_CALL = "IAS_SDK_CallJS_Game";
    public final static String IAS_GAME_CONSOLE = "IAS_SDK_Console_Game";
    public final static String IAS_IAM_JS = "IAS_SDK_GetJS_IAM";
    public final static String IAS_IAM_JS_CALL = "IAS_SDK_CallJS_IAM";
    public final static String IAS_IAM_CONSOLE = "IAS_SDK_Console_IAM";
    public final static String IAS_BANNER_JS = "IAS_SDK_GetJS_Banner";
    public final static String IAS_BANNER_JS_CALL = "IAS_SDK_CallJS_Banner";
    public final static String IAS_BANNER_CONSOLE = "IAS_SDK_Console_Banner";
    public final static String IAS_NETWORK = "IAS_SDK_Network";

    public static boolean isWebViewLogTag(String tag) {
        switch (tag) {
            case IAS_STORY_JS:
            case IAS_STORY_JS_CALL:
            case IAS_STORY_CONSOLE:
            case IAS_GAME_JS:
            case IAS_GAME_JS_CALL:
            case IAS_GAME_CONSOLE:
            case IAS_IAM_JS:
            case IAS_IAM_JS_CALL:
            case IAS_IAM_CONSOLE:
            case IAS_BANNER_JS:
            case IAS_BANNER_JS_CALL:
            case IAS_BANNER_CONSOLE:
                return true;
            default:
                return false;
        }
    }
}
