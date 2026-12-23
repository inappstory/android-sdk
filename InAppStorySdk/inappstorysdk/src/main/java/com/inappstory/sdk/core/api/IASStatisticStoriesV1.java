package com.inappstory.sdk.core.api;

import java.util.List;

public interface IASStatisticStoriesV1 extends StatDisabled {
    void refreshTimer();
    List<List<Object>> extractCurrentStatistic();
    void addPreviewStatisticEvent(List<Integer> vals);
    void sendStatistic();
    void completeCurrentStatisticEvent(boolean clearEvent);
    void completeCurrentStatisticEvent();
    void createNewSlideStatisticEvent(int storyId, int index);
    void changeCurrentEventTypeToLink(int storyId, int slideIndex);
    void addDeeplinkClickStatistic(int id);
    void addGameClickStatistic(int id);
    void restartSchedule();
    void refreshCurrentState();
    void clearCurrentState();
}
