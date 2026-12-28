package com.inappstory.sdk.stories.outercallbacks.common.reader;

public class SoundStatus {
    public SoundStatus(boolean isOn) {
        this.isOn = isOn;
    }

    public boolean isOn() {
        return isOn;
    }

    private boolean isOn;
}
