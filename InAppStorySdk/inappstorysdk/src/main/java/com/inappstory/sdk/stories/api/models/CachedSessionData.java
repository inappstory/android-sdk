package com.inappstory.sdk.stories.api.models;


import com.inappstory.sdk.core.network.content.models.StoryPlaceholder;

import java.util.List;

public class CachedSessionData {
    public String userId;
    public String locale;
    public float previewAspectRatio;
    public String tags;
    public List<StoryPlaceholder> placeholders;
    public String sessionId;
    public String layoutUpdatedAt;
    public String layoutCachePrefix;
    public boolean isGameReaderDefaultFullscreen;
    public String testKey;
    public String token;
    public boolean anonymous;
    public boolean isAllowUGC;
    public boolean preloadGames;

}
