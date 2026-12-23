package com.inappstory.sdk.stories.statistic;

import com.inappstory.sdk.InAppStoryService;
import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.core.api.IASDataSettingsHolder;
import com.inappstory.sdk.core.api.IASStatistic;
import com.inappstory.sdk.core.api.IASStatisticStoriesV1;
import com.inappstory.sdk.core.utils.ConnectionCheck;
import com.inappstory.sdk.core.utils.ConnectionCheckCallback;
import com.inappstory.sdk.network.callbacks.NetworkCallback;
import com.inappstory.sdk.core.network.content.models.SessionResponse;
import com.inappstory.sdk.stories.api.models.StatisticSendObject;
import com.inappstory.sdk.utils.ScheduledTPEManager;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class IASStatisticStoriesV1Impl implements IASStatisticStoriesV1 {

    private String userId;
    private String locale;

    public IASStatisticStoriesV1Impl(IASCore core, String userId, String locale, boolean disabled) {
        this.core = core;
        this.disabled = disabled;
        this.userId = userId;
        this.locale = locale;
    }

    private final IASCore core;

    @Override
    public void refreshCurrentState() {
        synchronized (eventLock) {
            if (currentEvent == null) return;
            currentEvent.eventType = 1;
            currentEvent.timer = System.currentTimeMillis();
        }
    }

    @Override
    public void clearCurrentState() {
        synchronized (eventLock) {
            currentEvent = null;
        }
    }

    @Override
    public void restartSchedule() {
        statisticScheduledThread.shutdownNow();
        submitRunnable();
    }

    @Override
    public void refreshTimer() {
        synchronized (eventLock) {
            if (currentEvent != null) {
                currentEvent.timer = System.currentTimeMillis();
            }
        }
    }

    private final Object statArrayLock = new Object();
    private final Object previewLock = new Object();

    private void putStatistic(List<Object> statEventVector) {
        synchronized (statArrayLock) {
            if (statEventVector != null && !statEventVector.isEmpty()) {
                statEventVector.add(1, eventCount);
                eventCount++;
                statistic.add(statEventVector);
            }
        }
    }

    @Override
    public List<List<Object>> extractCurrentStatistic() {
        List<List<Object>> extractedStatistic;
        synchronized (statArrayLock) {
            extractedStatistic = new ArrayList<>(statistic);
            statistic.clear();
        }
        return extractedStatistic;
    }

    private final List<List<Object>> statistic = new ArrayList<>();


    private final Runnable statisticUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            sendStatistic();

        }
    };

    private void submitRunnable() {
        long statisticUpdateInterval = 15000;
        statisticScheduledThread.scheduleAtFixedRate(
                statisticUpdateRunnable,
                statisticUpdateInterval,
                statisticUpdateInterval,
                TimeUnit.MILLISECONDS
        );
    }

    private ScheduledTPEManager statisticScheduledThread =
            new ScheduledTPEManager();


    @Override
    public void addPreviewStatisticEvent(List<Integer> vals) {
        InAppStoryService service = InAppStoryService.getInstance();
        if (service == null) return;
        IASStatistic iasStatistic = core.statistic();
        boolean firstSend = !iasStatistic.hasViewedIds();
        List<Object> sendObject = new ArrayList<Object>();
        sendObject.add(5);
        synchronized (previewLock) {
            for (Integer val : vals) {
                if (!iasStatistic.hasViewedId(val)) {
                    sendObject.add(val);
                    iasStatistic.addViewedId(val);
                }
            }
        }

        if (sendObject.size() > 2) {
            putStatistic(sendObject);
        }

        if (firstSend) {
            sendStatistic();
        }
    }

    @Override
    public void sendStatistic() {
        final String sessionId = ((IASDataSettingsHolder) core.settingsAPI()).sessionIdOrEmpty();
        if (sessionId.isEmpty()) return;
        synchronized (statArrayLock) {
            if (statistic.isEmpty()) {
                return;
            }
            if (softDisabled()) {
                statistic.clear();
                return;
            }
        }
        new ConnectionCheck().check(core.appContext(), new ConnectionCheckCallback(core) {
            @Override
            public void success() {
                try {
                    final List<List<Object>> currentStatistic = extractCurrentStatistic();
                    StatisticSendObject statisticObjectToSend = new StatisticSendObject(
                            sessionId,
                            currentStatistic
                    );
                    final String updateUUID = core.statistic().profiling().addTask(
                            "api_session_update"
                    );
                    core.network().enqueue(
                            core.network().getApi().sessionUpdate(
                                    statisticObjectToSend,
                                    userId,
                                    locale
                            ),
                            new NetworkCallback<SessionResponse>() {
                                @Override
                                public void onSuccess(SessionResponse response) {
                                    core.statistic().profiling().setReady(updateUUID);
                                }

                                @Override
                                public void errorDefault(String message) {
                                    core.statistic().profiling().setReady(updateUUID);
                                    synchronized (statArrayLock) {
                                        statistic.addAll(currentStatistic);
                                    }

                                }

                                @Override
                                public Type getType() {
                                    return SessionResponse.class;
                                }
                            });

                } catch (Exception e) {
                    core.exceptionManager().createExceptionLog(e);
                }
            }
        });

    }

    @Override
    public boolean disabled() {
        return disabled;
    }

    @Override
    public boolean softDisabled() {
        return softDisabled || disabled;
    }

    private boolean disabled;
    private boolean softDisabled;

    @Override
    public void disabled(boolean softDisabled, boolean disabled) {
        this.softDisabled = softDisabled;
        this.disabled = disabled;
    }


    private StatisticEvent currentEvent;

    private void addStatisticEvent(int eventType, int storyId, int index) {
        synchronized (eventLock) {
            currentEvent = new StatisticEvent(eventType, storyId, index);
        }
    }

    private void addCompletedStatisticEvent(int eventType, int storyId, int index, Integer time) {
        ArrayList<Object> statObject = new ArrayList<>();
        statObject.add(eventType);
        statObject.add(storyId);
        statObject.add(index);
        statObject.add(time != null ? time : 0);
        putStatistic(statObject);
    }


    private int eventCount = 0;
    private final Object eventLock = new Object();

    @Override
    public void completeCurrentStatisticEvent(boolean clearEvent) {
        StatisticEvent event = new StatisticEvent();
        synchronized (eventLock) {
            if (currentEvent == null) return;
            event.eventType = currentEvent.eventType;
            event.storyId = currentEvent.storyId;
            event.index = currentEvent.index;
            event.timer = currentEvent.timer;
            if (clearEvent)
                currentEvent = null;
        }

        ArrayList<Object> statObject = new ArrayList<>();
        statObject.add(event.eventType);
        statObject.add(event.storyId);
        statObject.add(event.index);
        statObject.add(Math.max(System.currentTimeMillis() - event.timer, 0));
        putStatistic(statObject);

    }

    @Override
    public void completeCurrentStatisticEvent() {
        completeCurrentStatisticEvent(true);
    }

    @Override
    public void createNewSlideStatisticEvent(int storyId, int index) {
        StatisticEvent event;
        synchronized (eventLock) {
            event = currentEvent;
            currentEvent = new StatisticEvent(1, storyId, index);
        }
        if (event == null) return;
        ArrayList<Object> statObject = new ArrayList<>();
        statObject.add(event.eventType);
        statObject.add(event.storyId);
        statObject.add(event.index);
        statObject.add(Math.max(System.currentTimeMillis() - event.timer, 0));
        putStatistic(statObject);
    }


    @Override
    public void changeCurrentEventTypeToLink(int storyId, int slideIndex) {
        synchronized (eventLock) {
            if (currentEvent != null) {
                if (currentEvent.index == slideIndex && currentEvent.storyId == storyId) {
                    currentEvent.eventType = 2;
                }
            }
        }
    }

    @Override
    public void addDeeplinkClickStatistic(int id) {
        completeCurrentStatisticEvent();
        addCompletedStatisticEvent(1, id, 0, 0);
        addCompletedStatisticEvent(2, id, 0, 0);
    }

    @Override
    public void addGameClickStatistic(int id) {
        completeCurrentStatisticEvent();
        addCompletedStatisticEvent(1, id, 0, 0);
    }
}
