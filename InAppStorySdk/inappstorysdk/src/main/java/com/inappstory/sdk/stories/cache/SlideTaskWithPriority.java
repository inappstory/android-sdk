package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

abstract class SlideTaskWithPriority {
    final SlideTaskPriorityType priorityType;
    final SlideTaskKey key;

    SlideTaskWithPriority(SlideTaskPriorityType priorityType, SlideTaskKey key) {
        this.priorityType = priorityType;
        this.key = key;
    }

    abstract long getPriorityMultiplierByType();
    abstract ContentType getContentType();
}