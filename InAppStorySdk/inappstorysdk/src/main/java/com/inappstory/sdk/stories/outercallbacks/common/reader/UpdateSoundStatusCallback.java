package com.inappstory.sdk.stories.outercallbacks.common.reader;

import com.inappstory.sdk.core.api.IASCallback;

public interface UpdateSoundStatusCallback extends IASCallback {
    void updateSoundStatus(
            SlideData slideData,
            SoundStatus newStatus
    );
}
