package com.wayguard.backend.util;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class StringUtils {

    private StringUtils() {
    }

    public static String trimToUpper(String value) {
        return value != null && !value.isBlank() ? value.trim().toUpperCase() : null;
    }

    public static String trim(String value) {
        return value != null && !value.isBlank() ? value.trim() : null;
    }

    public static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }

    public static String capitalizeWords(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return Arrays.stream(text.toLowerCase().split("[_\\s]+"))
                .filter(part -> !part.isEmpty())
                .map(part -> part.substring(0, 1).toUpperCase() + part.substring(1))
                .collect(Collectors.joining(" "));
    }
}
