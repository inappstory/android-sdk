package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

import java.util.Objects;

public class StoryTaskKeyWithSource {
    String contentId;
    ContentType contentType;
    boolean isUITask;

    StoryTaskKeyWithSource(
            String contentId,
            ContentType contentType,
            boolean isUITask
    ) {
        this.contentId = contentId;
        this.contentType = contentType;
        this.isUITask = isUITask;
    }

    StoryTaskKeyWithSource(
            StoryTaskKey storyTaskKey,
            boolean isUITask
    ) {
        this.contentId = storyTaskKey.contentId;
        this.contentType = storyTaskKey.contentType;
        this.isUITask = isUITask;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StoryTaskKeyWithSource)) return false;
        StoryTaskKeyWithSource that = (StoryTaskKeyWithSource) o;
        return isUITask == that.isUITask &&
                Objects.equals(contentId, that.contentId) &&
                contentType == that.contentType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(contentId, contentType, isUITask);
    }
}
