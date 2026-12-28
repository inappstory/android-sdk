package com.inappstory.sdk.stories.outercallbacks.common.reader;

import com.inappstory.sdk.core.api.IASCallback;

public interface SoundUpdateStatusCallback extends IASCallback {
    void updateStatus(
            SlideData slideData,
            SoundStatus newStatus
    );
}
