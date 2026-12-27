package com.gathin.tvhome;

/** greeting_name with two names joined by " & " ("Ann & Bob"), said in either order. */
final class GreetingNames {
    private static final String AND = " & ";

    private GreetingNames() {
    }

    /** The name as written, or its two names swapped; a name without exactly one " & " stays as it is. */
    static String order(String name, boolean swapped) {
        int at = name.indexOf(AND);
        if (!swapped || at <= 0 || name.indexOf(AND, at + 1) >= 0) return name;
        String first = name.substring(0, at).trim(), second = name.substring(at + AND.length()).trim();
        if (first.isEmpty() || second.isEmpty()) return name;
        return second + AND + first;
    }

    /** What the screen shows: " & " is how names are written in the file; French says "et". */
    static String shown(String text, String language) {
        return "fr".equals(language) ? text.replace(AND, " et ") : text;
    }
}
