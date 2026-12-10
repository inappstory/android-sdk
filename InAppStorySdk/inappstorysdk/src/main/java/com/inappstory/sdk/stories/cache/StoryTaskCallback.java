package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.core.data.IReaderContent;
import com.inappstory.sdk.stories.api.models.ContentType;

public interface StoryTaskCallback {
    void onLoaded(IReaderContent story, StoryTaskKey idAndType);
    void onError(StoryTaskKey contentIdAndType);
}
