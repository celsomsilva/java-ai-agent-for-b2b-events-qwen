package com.celso.agentdemo;

import java.util.List;

/**
 * AI-generated suggestions for a business conversation.
 */
record LeadProfile(
        List<String> priorities,
        List<String> interests,
        String angle
) {

    LeadProfile {
        priorities = pair(priorities);
        interests = pair(interests);
        angle = clean(angle);
    }

    private static List<String> pair(List<String> items) {

        if (items == null || items.size() != 2) {
            throw new IllegalArgumentException(
                    "Expected two suggestions."
            );
        }

        String first = clean(items.get(0));
        String second = clean(items.get(1));

        if (first.equalsIgnoreCase(second)) {
            throw new IllegalArgumentException(
                    "Duplicate suggestions."
            );
        }

        return List.of(first, second);
    }

    private static String clean(String value) {

        if (value == null
                || value.isBlank()
                || value.length() > 200
                || value.lines().count() > 1
                || value.matches(".*[\\[\\]{}<>].*")) {

            throw new IllegalArgumentException(
                    "Invalid profile field."
            );
        }

        return value.strip();
    }
}
