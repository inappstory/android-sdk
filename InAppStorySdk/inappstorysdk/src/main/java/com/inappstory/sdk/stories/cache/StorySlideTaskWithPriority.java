package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

class StorySlideTaskWithPriority extends SlideTaskWithPriority {
    StorySlideTaskWithPriority(
            SlideTaskPriorityType priorityType,
            SlideTaskKey key
    ) {
        super(priorityType, key);
    }

    @Override
    long getPriorityMultiplierByType() {
        switch (priorityType) {
            case STORY_UI_CURRENT:
                return 1;
            case STORY_UI_CURRENT_SLIDE0:
                return 7;
            case STORY_UI_CURRENT_SLIDE1:
                return 6;
            case STORY_UI_NEXT_SLIDE0:
                return 5;
            case STORY_UI_NEXT_SLIDE1:
                return 3;
            case STORY_UI_PREV_SLIDE0:
                return 4;
            case STORY_UI_PREV_SLIDE1:
                return 2;
            default:
                return 0;
        }
    }

    @Override
    ContentType getContentType() {
        return ContentType.STORY;
    }
}