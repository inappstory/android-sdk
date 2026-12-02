package com.inappstory.sdk.stories.cache.usecases;


import android.util.Log;
import android.util.Pair;

import androidx.annotation.WorkerThread;

import com.inappstory.sdk.core.IASCore;
import com.inappstory.sdk.lrudiskcache.CacheJournalItem;
import com.inappstory.sdk.lrudiskcache.LruDiskCache;
import com.inappstory.sdk.stories.cache.DownloadFileState;
import com.inappstory.sdk.stories.cache.vod.BytesForRange;
import com.inappstory.sdk.stories.cache.vod.ContentRange;
import com.inappstory.sdk.stories.cache.vod.VODCacheItemPart;
import com.inappstory.sdk.stories.cache.vod.VODCacheJournal;
import com.inappstory.sdk.stories.cache.vod.VODCacheJournalItem;
import com.inappstory.sdk.stories.cache.vod.VODDownloader;
import com.inappstory.sdk.utils.FilePathCacheGenerator;
import com.inappstory.sdk.utils.FilePathCacheType;

import java.io.File;
import java.util.ArrayList;

public class StoryVODResourceFileUseCase extends GetCacheFileUseCase<StoryVODResourceFileUseCaseResult> {
    private final String url;
    private final long rangeStart;
    private final long rangeEnd;


    public StoryVODResourceFileUseCase(
            IASCore core,
            String url,
            String uniqueKey,
            long rangeStart,
            long rangeEnd
    ) {
        super(core);
        this.url = url;
        this.uniqueKey = uniqueKey;
        this.rangeStart = rangeStart;
        this.rangeEnd = rangeEnd;
        this.filePath = new FilePathCacheGenerator(
                url,
                core,
                FilePathCacheType.STORY_VOD_RESOURCE
        ).generate();
    }

    @WorkerThread
    @Override
    public StoryVODResourceFileUseCaseResult getFile() {
        downloadLog.generateRequestLog(url);
        DownloadFileState fileState = getCache().get(uniqueKey);
        VODCacheJournal vodCacheJournal = core.cachesHolder().getVodCacheJournal();
        VODCacheJournalItem vodJournalItem = vodCacheJournal.getItem(uniqueKey);
        VODDownloader vodDownloader = new VODDownloader(core);
        Pair<ContentRange, byte[]> result = null;
        if (fileState != null
                && fileState.file != null
                && fileState.file.exists()
                && vodJournalItem != null
                && vodJournalItem.hasPart(rangeStart, rangeEnd)
        ) {
            Log.e("VOD_Download", url + " local try " + rangeStart + " " + rangeEnd);
            result = vodDownloader.getBytesFromFile(
                    new ContentRange(
                            rangeStart,
                            rangeEnd,
                            vodJournalItem.getFullSize()
                    ),
                    fileState.file.getAbsolutePath()
            );
            if (result != null) {
                Log.e("VOD_Download", url + " local success " + rangeStart + " " + rangeEnd);
                downloadLog.generateResponseLog(true, filePath);
                downloadLog.sendRequestResponseLog();
                return new StoryVODResourceFileUseCaseResult(
                        result.first,
                        fileState.file,
                        true
                );
            }
        }
        BytesForRange bytesForRange;
        if (vodJournalItem == null) {
            vodJournalItem = generateVODCacheItem();
            vodCacheJournal.putItem(vodJournalItem);
        }
        try {
            downloadLog.sendRequestLog();
            downloadLog.generateResponseLog(false, filePath);
            Log.e("VOD_Download", url + " download try " + rangeStart + " " + rangeEnd);
            bytesForRange =
                    vodDownloader.downloadBytes(
                            url,
                            rangeStart,
                            rangeEnd,
                            getCache().getCacheDir().getFreeSpace()
                    );
            downloadLog.sendResponseLog();
            if (bytesForRange != null) {
                Log.e("VOD_Download", url + " download success " + rangeStart + " " + rangeEnd);
                if (vodDownloader.putBytesToFile(rangeStart, bytesForRange.content(), filePath)) {

                    Log.e("VOD_Download", url + " download put " + rangeStart + " " + rangeEnd);
                    vodJournalItem.setFullSize(bytesForRange.range().length());
                    vodJournalItem.addPart(rangeStart, rangeEnd);
                    vodCacheJournal.putItem(vodJournalItem);
                    long size = vodJournalItem.getDownloadedSize();
                    CacheJournalItem cacheJournalItem = generateCacheItem(size, size);
                    getCache().put(cacheJournalItem);
                    return new StoryVODResourceFileUseCaseResult(
                            bytesForRange.range(),
                            new File(filePath),
                            false
                    );
                }
            }
        } catch (Exception e) {
            Log.e("VOD_Download", url + " download failed " + rangeStart + " " + rangeEnd + " " + e.getMessage());
            e.printStackTrace();
            return null;
        }
        Log.e("VOD_Download", url + " download failed " + rangeStart + " " + rangeEnd);
        return null;
    }

    private VODCacheJournalItem generateVODCacheItem() {
        return new VODCacheJournalItem(
                null,
                uniqueKey,
                null,
                null,
                new ArrayList<VODCacheItemPart>(),
                null,
                0,
                url,
                System.currentTimeMillis()
        );
    }


    @Override
    protected LruDiskCache getCache() {
        return core.cachesHolder().getVodCache();
    }

}
