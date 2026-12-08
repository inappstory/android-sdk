package com.inappstory.sdk.stories.cache;

import java.util.List;

public class StoryTaskPriorityManager {
    List<ContentIdAndType> storyTaskKeys;
    List<ContentIdAndType> completedStoryTaskKeys;

    ContentIdAndType mainUIStoryTaskKey;
    ContentIdAndType leftUIStoryTaskKey;
    ContentIdAndType rightUIStoryTask;
}
