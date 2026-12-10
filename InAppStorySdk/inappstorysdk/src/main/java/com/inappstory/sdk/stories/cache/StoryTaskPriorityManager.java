package com.inappstory.sdk.stories.cache;

import android.util.Log;

import androidx.annotation.NonNull;

import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.core.data.IReaderContent;
import com.inappstory.sdk.stories.api.models.ContentType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class StoryTaskPriorityManager {

    private final Object lock = new Object();

    private final Set<StoryTaskKey> completedStoryTaskKeys = new HashSet<>();
    private final IASCore core;

    private StoryTaskKey mainUIStoryTaskKey;
    private StoryTaskKey leftUIStoryTaskKey;
    private StoryTaskKey rightUIStoryTaskKey;
    private StoryTaskKey singleStoryTaskKey;

    private StoryTaskKeyWithSource launchedKey;

    private boolean readerIsOpened;

    private final Map<StoryTaskKey, StoryTaskCallback> singleCallbacks
            = new HashMap<>();
    private StoryTaskCallback uiCallback = null;

    public StoryTaskPriorityManager(IASCore core) {
        this.core = core;
    }

    public void clearAllTasks() {
        synchronized (lock) {
            completedStoryTaskKeys.clear();
            mainUIStoryTaskKey = null;
            leftUIStoryTaskKey = null;
            rightUIStoryTaskKey = null;
            singleStoryTaskKey = null;
            launchedKey = null;
        }
    }

    public void openReader() {
        synchronized (lock) {
            if (readerIsOpened) return;
            readerIsOpened = true;
            singleCallbacks.clear();
            singleStoryTaskKey = null;
            mainUIStoryTaskKey = null;
            leftUIStoryTaskKey = null;
            rightUIStoryTaskKey = null;
        }
    }

    public void closeReader() {
        synchronized (lock) {
            readerIsOpened = false;
            if (launchedKey != null && launchedKey.isUITask)
                launchedKey = null;
            mainUIStoryTaskKey = null;
            leftUIStoryTaskKey = null;
            rightUIStoryTaskKey = null;
        }
    }

    public void uiCallback(StoryTaskCallback callback) {
        this.uiCallback = callback;
    }

    public boolean addSingleStoryTask(
            String idOrAlias,
            @NonNull ContentType contentType,
            boolean forced,
            @NonNull StoryTaskCallback callback
    ) {
        if (idOrAlias == null || idOrAlias.isEmpty()) {
            Log.d("IAS_Internal_Log",
                    "idOrAlias cannot be null or empty"
            );
            return false;
        }
        synchronized (lock) {
            if (forced || !readerIsOpened) {
                singleCallbacks.remove(singleStoryTaskKey);
                singleStoryTaskKey = new StoryTaskKey(
                        idOrAlias,
                        contentType
                );
                singleCallbacks.put(
                        singleStoryTaskKey, callback
                );
                return true;
            } else
                return false;
        }
    }

    public void addReaderTask(
            @NonNull Integer mainId,
            Integer leftId,
            Integer rightId,
            @NonNull ContentType contentType
    ) {
        synchronized (lock) {
            if (!readerIsOpened) return;
            this.mainUIStoryTaskKey = createTaskKey(mainId, contentType);
            this.leftUIStoryTaskKey = createTaskKey(leftId, contentType);
            this.rightUIStoryTaskKey = createTaskKey(rightId, contentType);

        }
    }

    private StoryTaskKey createTaskKey(Integer id, ContentType contentType) {
        return id != null ? new StoryTaskKey(Integer.toString(id), contentType) : null;
    }

    StoryTaskKeyWithSource getTask() {
        StoryTaskKeyWithSource res = null;
        synchronized (lock) {
            if (launchedKey != null) return null;
            if (mainUIStoryTaskKey != null) {
                res = new StoryTaskKeyWithSource(
                        mainUIStoryTaskKey,
                        true
                );
                mainUIStoryTaskKey = null;
            }
            if (rightUIStoryTaskKey != null) {
                res = new StoryTaskKeyWithSource(
                        rightUIStoryTaskKey,
                        true
                );
                rightUIStoryTaskKey = null;
            }
            if (leftUIStoryTaskKey != null) {
                res = new StoryTaskKeyWithSource(
                        leftUIStoryTaskKey,
                        true
                );
                leftUIStoryTaskKey = null;
            }
            if (singleStoryTaskKey != null) {
                res = new StoryTaskKeyWithSource(
                        singleStoryTaskKey,
                        false
                );
                singleStoryTaskKey = null;
            }
        }
        return res;
    }

    boolean launchTask(StoryTaskKeyWithSource taskKeyWithSource) {
        synchronized (lock) {
            if (launchedKey != null) return false;

            if (taskKeyWithSource.isUITask) {
                StoryTaskKey taskKey = new StoryTaskKey(taskKeyWithSource);
                if (completedStoryTaskKeys.contains(taskKey)) {
                    try {
                        IReaderContent readerContent = core
                                .contentHolder()
                                .readerContent()
                                .getByIdAndType(
                                        Integer.parseInt(taskKey.contentId),
                                        taskKey.contentType
                                );
                        if (readerContent != null) {
                            notifySuccessUITaskListeners(taskKey, readerContent);
                            return false;
                        }
                    } catch (Exception e) {
                        Log.d("IAS_Internal_Log",
                                "Failed to get cached model for completed task: " + e.getMessage()
                        );
                    }
                }
            }
            launchedKey = taskKeyWithSource;
        }
        return true;
    }

    void taskIsComplete(
            StoryTaskKeyWithSource taskKeyWithSource,
            IReaderContent readerContent
    ) {
        StoryTaskKey taskKey = new StoryTaskKey(taskKeyWithSource);
        synchronized (lock) {
            if (Objects.equals(launchedKey, taskKeyWithSource)) {
                launchedKey = null;
                completedStoryTaskKeys.add(taskKey);
                if (taskKeyWithSource.isUITask)
                    notifySuccessUITaskListeners(taskKey, readerContent);
                else
                    notifySuccessSingleTaskListeners(taskKey, readerContent);
            } else {
                Log.d(
                        "IAS_Internal_Log",
                        "Completed and launched tasks are not equal"
                );
            }
        }
    }

    void taskIsError(
            StoryTaskKeyWithSource taskKeyWithSource
    ) {
        StoryTaskKey taskKey = new StoryTaskKey(taskKeyWithSource);
        synchronized (lock) {
            if (Objects.equals(taskKeyWithSource, launchedKey)) {
                launchedKey = null;
                completedStoryTaskKeys.add(taskKey);
                if (taskKeyWithSource.isUITask)
                    notifyErrorUITaskListeners(taskKey);
                else
                    notifyErrorSingleTaskListeners(taskKey);
            } else {
                Log.d(
                        "IAS_Internal_Log",
                        "Completed and launched tasks are not equal"
                );
            }
        }
    }

    private void notifySuccessUITaskListeners(
            StoryTaskKey taskKey,
            IReaderContent readerContent
    ) {
        StoryTaskCallback callback;
        synchronized (lock) {
            callback = uiCallback;
        }
        if (callback != null) {
            callback.onLoaded(readerContent, taskKey);
        }
    }

    private void notifyErrorUITaskListeners(StoryTaskKey taskKey) {
        StoryTaskCallback callback;
        synchronized (lock) {
            callback = uiCallback;
        }
        if (callback != null) {
            callback.onError(taskKey);
        }
    }

    private void notifySuccessSingleTaskListeners(
            StoryTaskKey taskKey,
            IReaderContent readerContent
    ) {
        StoryTaskCallback callback;
        synchronized (lock) {
            callback = singleCallbacks.remove(taskKey);
        }
        if (callback != null) {
            callback.onLoaded(readerContent, taskKey);
        }
    }

    private void notifyErrorSingleTaskListeners(
            StoryTaskKey taskKey
    ) {
        StoryTaskCallback callback;
        synchronized (lock) {
            callback = singleCallbacks.remove(taskKey);
        }
        if (callback != null) {
            callback.onError(taskKey);
        }
    }
}
