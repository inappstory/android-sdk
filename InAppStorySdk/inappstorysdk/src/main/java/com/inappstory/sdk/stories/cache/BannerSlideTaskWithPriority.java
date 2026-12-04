package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

class BannerSlideTaskWithPriority extends SlideTaskWithPriority {
    BannerSlideTaskWithPriority(
            SlideTaskPriorityType priorityType,
            SlideTaskKey key
    ) {
        super(priorityType, key);
    }

    @Override
    long getPriorityMultiplierByType() {
        switch (priorityType) {
            case BANNER_BG:
                return 1;
            case BANNER_UI_CURRENT:
                return 4;
            case BANNER_UI_NEXT:
                return 3;
            case BANNER_UI_PREV:
                return 2;
            default:
                return 0;
        }
    }

    @Override
    ContentType getContentType() {
        return ContentType.BANNER;
    }
}