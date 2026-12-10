package io.github.brainage04.hudrendererlib.util;

public class StringUtils {
    private static final int ASCII_CASE_BIT = 32;

    public static char toUpperCase(final char c) {
        if (c >= 'a' && c <= 'z') {
            return (char) (c & ~ASCII_CASE_BIT);
        }

        return c;
    }

    public static String pascalCaseToHumanReadable(final String input) {
        final StringBuilder output = new StringBuilder(input.length());
        output.append(toUpperCase(input.charAt(0)));

        for (int i = 1; i < input.length(); i++) {
            if (input.charAt(i) >= 'A' && input.charAt(i) <= 'Z') {
                output.append(' ');
            }

            output.append(input.charAt(i));
        }

        return output.toString();
    }
}
