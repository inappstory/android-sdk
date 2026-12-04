package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

class IAMSlideTaskWithPriority extends SlideTaskWithPriority {
    IAMSlideTaskWithPriority(
            SlideTaskPriorityType priorityType,
            SlideTaskKey key
    ) {
        super(priorityType, key);
    }

    @Override
    long getPriorityMultiplierByType() {
        switch (priorityType) {
            case IAM_UI_CURRENT:
                return 2;
            case IAM_BG:
                return 1;
            default:
                return 0;
        }
    }

    @Override
    ContentType getContentType() {
        return ContentType.IN_APP_MESSAGE;
    }
}