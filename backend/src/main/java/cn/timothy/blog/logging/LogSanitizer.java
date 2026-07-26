package cn.timothy.blog.logging;

import java.util.regex.Pattern;

public final class LogSanitizer {

    private static final Pattern CHAT_CODE_PATH = Pattern.compile("(/api/chat/conversations/)[^/]+");
    private static final Pattern ADMIN_CHAT_ID_PATH = Pattern.compile("(/api/admin/chats/)[^/]+");

    private LogSanitizer() {
    }

    public static String value(String value, int maxLength, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String singleLine = value.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        int safeMaxLength = Math.max(1, maxLength);
        return singleLine.length() <= safeMaxLength
            ? singleLine
            : singleLine.substring(0, safeMaxLength);
    }

    public static String path(String path) {
        String normalized = value(path, 512, "-");
        normalized = CHAT_CODE_PATH.matcher(normalized).replaceFirst("$1{code}");
        normalized = ADMIN_CHAT_ID_PATH.matcher(normalized).replaceFirst("$1{id}");
        return value(normalized, 256, "-");
    }
}
