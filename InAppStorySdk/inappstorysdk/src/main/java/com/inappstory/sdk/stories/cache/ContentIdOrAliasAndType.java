package com.inappstory.sdk.stories.cache;

import com.inappstory.sdk.stories.api.models.ContentType;

import java.util.Objects;

public class ContentIdOrAliasAndType {
    public ContentIdOrAliasAndType(String storyIdOrAlias, ContentType contentType) {
        this.storyIdOrAlias = storyIdOrAlias;
        this.contentType = contentType;
    }

    public String storyIdOrAlias;
    public ContentType contentType;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContentIdOrAliasAndType that = (ContentIdOrAliasAndType) o;
        return Objects.equals(that.storyIdOrAlias, storyIdOrAlias) && contentType == that.contentType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(storyIdOrAlias, contentType);
    }

    @Override
    public String toString() {
        return "ContentIdAndType{" +
                "contentIdOrAlias=" + storyIdOrAlias +
                ", contentType=" + contentType +
                '}';
    }
}