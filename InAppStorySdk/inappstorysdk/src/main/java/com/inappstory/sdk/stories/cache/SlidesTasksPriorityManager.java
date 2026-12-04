package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SlidesTasksPriorityManager {
    private final List<ContentType> readerStack = new ArrayList<>();
    private final List<SlideTaskWithPriority> phantomTaskPriorities = new ArrayList<>();
    private final Set<SlideTaskKey> actualTasks = new HashSet<>();
    private final Set<SlideTaskKey> completedTasks = new HashSet<>();

    private final Object lock = new Object();

    public SlidesTasksPriorityManager() {
        synchronized (lock) {
            readerStack.add(ContentType.BANNER);
        }
    }

    void completeTask(SlideTaskKey key) {
        synchronized (lock) {
            completedTasks.add(key);
            actualTasks.remove(key);
            Iterator<SlideTaskWithPriority> iterator = phantomTaskPriorities.iterator();
            while (iterator.hasNext()) {
                SlideTaskWithPriority kwp = iterator.next();
                if (kwp.key.equals(key)) {
                    iterator.remove();
                }
            }
        }
    }

    public void addActualTasks(List<SlideTaskKey> keys) {
        synchronized (lock) {
            actualTasks.addAll(keys);
        }
    }

    public void addActualTask(SlideTaskKey key) {
        synchronized (lock) {
            actualTasks.add(key);
        }
    }

    public void openReader(ContentType type) {
        synchronized (lock) {
            readerStack.remove(type);
            readerStack.add(0, type);
        }
    }

    public void closeReader(ContentType type) {
        synchronized (lock) {
            readerStack.remove(type);
            if (type == ContentType.STORY) {
                Iterator<SlideTaskWithPriority> iterator = phantomTaskPriorities.iterator();
                while (iterator.hasNext()) {
                    SlideTaskWithPriority task = iterator.next();
                    if (task.getContentType() == type) {
                        iterator.remove();
                        actualTasks.remove(task.key);
                    }
                }
            }
        }

    }

    public void updateSlideTaskPriorities(List<SlideTaskWithPriority> slideTaskPriorities) {
        synchronized (lock) {
            Iterator<SlideTaskWithPriority> iterator = phantomTaskPriorities.iterator();
            while (iterator.hasNext()) {
                SlideTaskWithPriority task = iterator.next();
                for (SlideTaskWithPriority updated : slideTaskPriorities) {
                    if (task.key.equals(updated.key)) {
                        iterator.remove();
                        break;
                    }
                }
            }
            for (SlideTaskWithPriority slideTaskPriority : slideTaskPriorities) {
                if (completedTasks.contains(slideTaskPriority.key)) continue;
                phantomTaskPriorities.add(slideTaskPriority);
            }
        }
    }

    private SlideTaskKey getMaxPrioritySlideTaskKey() {
        List<SlideTaskWithPriority> phantomTaskPrioritiesCopy;
        Set<SlideTaskKey> actualTasksCopy;
        Set<SlideTaskKey> completedTasksCopy;
        List<ContentType> readerStackCopy;
        synchronized (lock) {
            phantomTaskPrioritiesCopy = new ArrayList<>(phantomTaskPriorities);
            actualTasksCopy = new HashSet<>(actualTasks);
            completedTasksCopy = new HashSet<>(completedTasks);
            readerStackCopy = new ArrayList<>(readerStack);
        }
        int storyContentTypeMultiplier = 1;
        int bannerContentTypeMultiplier = 1;
        int iamContentTypeMultiplier = 1;
        int maxMultiplier = 101;
        for (ContentType type : readerStackCopy) {
            if (maxMultiplier == 1) break;
            switch (type) {
                case STORY:
                case UGC:
                    storyContentTypeMultiplier *= maxMultiplier;
                    break;
                case IN_APP_MESSAGE:
                    iamContentTypeMultiplier *= maxMultiplier;
                    break;
                case BANNER:
                    bannerContentTypeMultiplier *= maxMultiplier;
                    break;
            }
            maxMultiplier -= 50;
        }
        Map<ContentType, Integer> contentTypeMultipliers = new HashMap<>();
        contentTypeMultipliers.put(ContentType.STORY, storyContentTypeMultiplier);
        contentTypeMultipliers.put(ContentType.UGC, storyContentTypeMultiplier);
        contentTypeMultipliers.put(ContentType.IN_APP_MESSAGE, iamContentTypeMultiplier);
        contentTypeMultipliers.put(ContentType.BANNER, bannerContentTypeMultiplier);
        SlideTaskKey resTaskKey = null;
        long priority = 0;
        long localPriority;
        for (SlideTaskWithPriority task : phantomTaskPrioritiesCopy) {
            if (actualTasksCopy.contains(task.key) && !completedTasksCopy.contains(task.key)) {
                localPriority = task.getPriorityMultiplierByType() *
                        contentTypeMultipliers.get(task.getContentType());
                if (localPriority > priority) {
                    priority = localPriority;
                    resTaskKey = task.key;
                }
            }
        }
        synchronized (lock) {
            if (resTaskKey != null)
                actualTasks.remove(resTaskKey);
        }
        return resTaskKey;
    }
}
