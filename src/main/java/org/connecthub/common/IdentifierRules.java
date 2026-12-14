package org.connecthub.common;

/** IDs remain opaque strings; reject invalid text before accessing PostgreSQL. */
public final class IdentifierRules {
    public static final int MAX_LENGTH = 128;
    public static final String SAFE_TEXT = "[^\\p{Cc}\\p{Cs}]*";
    public static final String IDENTIFIER = "(?Us)(?=.*\\S)[^\\p{Cc}\\p{Cs}]+";
    private static final java.util.regex.Pattern PATTERN = java.util.regex.Pattern.compile(IDENTIFIER);

    private IdentifierRules() {}

    public static boolean valid(String id) {
        return id != null && id.codePointCount(0, id.length()) <= MAX_LENGTH && PATTERN.matcher(id).matches();
    }
}
