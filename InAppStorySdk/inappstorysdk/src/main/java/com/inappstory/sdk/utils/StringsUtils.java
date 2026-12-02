package com.inappstory.sdk.utils;


import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.inappstory.sdk.stories.cache.vod.ContentRange;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class StringsUtils {
    public static @NonNull String getNonNull(String str) {
        if (str == null) return "";
        return str;
    }

    public static MDStringModel generateMDStringReplacement(String raw) {
        Pattern p;
        try {
            p = Pattern.compile("\\[([^\\]]+)\\]\\(([^\\)]+)\\)");
        } catch (PatternSyntaxException ex) {
            ex.printStackTrace();
            return null;
        }
        String keyText = raw;
        String valueText = raw;
        Matcher matcher = p.matcher(raw);
        int index = 0;
        int keyCount = 0;
        List<MDStringReplacement> replacements = new ArrayList<>();
        while (true) {
            if (matcher.find(index)) {
                String key = "%%key" + keyCount + "%%";
                keyText = keyText.replace(matcher.group(0), key);
                valueText = valueText.replace(matcher.group(0), matcher.group(1));
                replacements.add(
                        new MDStringReplacement(
                                key, matcher.group(1), matcher.group(2)
                        )
                );
                keyCount++;
                index = matcher.end();
            } else {
                break;
            }
        }
        return new MDStringModel(raw, keyText, valueText, replacements);
    }

    public static String getErrorStringFromContext(Context context, @StringRes int resourceId) {
        if (context != null)
            return context.getResources().getString(resourceId);
        return "";
    }


    public static String getFormattedErrorStringFromContext(
            Context context,
            @StringRes int resourceId,
            Object... formatArgs
    ) {
        if (context != null)
            return context.getResources().getString(resourceId, formatArgs);
        return "";
    }

    public static int getBytesLength(String value) {
        if (value == null) return 0;
        int encodedLength = 0;
        try {
            encodedLength = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).length();
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
        return Math.max(value.getBytes(StandardCharsets.UTF_8).length, encodedLength);
    }

    public static String md5(final String s) {
        final String MD5 = "MD5";
        try {
            MessageDigest digest = java.security.MessageDigest
                    .getInstance(MD5);
            digest.update(s.getBytes());
            byte[] messageDigest = digest.digest();
            StringBuilder hexString = new StringBuilder();
            for (byte aMessageDigest : messageDigest) {
                String h = Integer.toHexString(0xFF & aMessageDigest);
                while (h.length() < 2)
                    h = "0" + h;
                hexString.append(h);
            }
            return hexString.toString();

        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
        } catch (Exception e) {
        }
        return "";
    }

    public static String getEscapedString(String raw) {
        return new EscapeString().escape(raw);
    }

    public static String getExtensionFromUrl(String url) {
        String croppedUrl = url.split("\\?")[0];
        String[] parts = croppedUrl.split("/");
        String name = parts[parts.length - 1];
        if (name.contains("."))
            return name.substring(name.lastIndexOf("."));
        else
            return "";
    }

    public static ContentRange parseContentRangeSafe(String rangeHeader, long fallbackLength) {
        if (rangeHeader == null || rangeHeader.trim().isEmpty()) {
            return new ContentRange(-1, -1, fallbackLength);
        }
        try {
            String normalized = rangeHeader.trim();
            String lowerNormalized = normalized.toLowerCase();
            if (lowerNormalized.startsWith("bytes=")) {
                normalized = normalized.substring(6).trim();
            } else if (lowerNormalized.startsWith("bytes ")) {
                normalized = normalized.substring(6).trim();
            }
            String[] slashParts = normalized.split("/", 2);
            String rangePart = slashParts[0].trim();

            String[] dashParts = rangePart.split("-", 2);
            if (dashParts.length != 2) {
                return new ContentRange(-1, -1, fallbackLength);
            }

            long start = Long.parseLong(dashParts[0].trim());
            long end = Long.parseLong(dashParts[1].trim());

            long totalLength = fallbackLength;
            if (slashParts.length > 1) {
                String totalPart = slashParts[1].trim();
                if (!totalPart.equals("*")) {
                    totalLength = Long.parseLong(totalPart);
                } else if (end >= start) {
                    totalLength = end + 1;
                }
            } else if (end >= start) {
                totalLength = end + 1;
            }

            return new ContentRange(start, end, totalLength);
        } catch (Exception e) {
            return new ContentRange(-1, -1, fallbackLength);
        }
    }

    public static ContentRange getRange(String rangeHeader, long contentLength) {
        String[] sections = rangeHeader.split("/");
        String rangeSection = "";
        rangeSection = sections[0];

        String rangeReplaced = rangeSection.replaceAll("[^0-9]+", " ").trim();
        String[] ranges = rangeReplaced.split(" ");
        long start = -1;
        long length = 0;
        try {
            start = Long.parseLong(ranges[0]);
        } catch (Exception e) {

        }
        long end = -1;
        try {
            end = Long.parseLong(ranges[1]);
        } catch (Exception e) {

        }
        if (sections.length == 2) {
            length = Long.parseLong(sections[1]);
        } else {
            if (end != -1) {
                length = end;
            } else {
                length = contentLength;
            }
        }
        return new ContentRange(start, end, length);
    }

    public static String escapeSingleQuotes(String raw) {
        return raw.replaceAll(Pattern.quote("'"), "'").replaceAll("'", "\\\\'");
    }
}
