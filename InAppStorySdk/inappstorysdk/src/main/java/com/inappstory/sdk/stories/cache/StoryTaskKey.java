package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

import java.util.Objects;

public class StoryTaskKey {
    String contentId;
    ContentType contentType;

    StoryTaskKey(
            String contentId,
            ContentType contentType
    ) {
        this.contentId = contentId;
        this.contentType = contentType;
    }

    StoryTaskKey(
            StoryTaskKeyWithSource taskKeyWithSource
    ) {
        this.contentId = taskKeyWithSource.contentId;
        this.contentType = taskKeyWithSource.contentType;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StoryTaskKey)) return false;
        StoryTaskKey that = (StoryTaskKey) o;
        return Objects.equals(contentId, that.contentId) &&
                contentType == that.contentType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(contentId, contentType);
    }
}
