package com.celso.agentdemo;

import java.util.List;

/**
 * Suggested talking points for a lead. Each pair contains two distinct
 * items, compared without regard to case after stripping whitespace.
 *
 * @param priorities two business goals
 * @param interests two security practices
 * @param angle suggested opening question
 */
record LeadProfile(
        List<String> priorities,
        List<String> interests,
        String angle
) {

    /**
     * Validates the suggestions and stores immutable copies of both pairs.
     *
     * @param priorities business goals in display order
     * @param interests security practices, with the invitation topic first
     * @param angle text for the opening question
     * @throws IllegalArgumentException if either pair is missing, has the wrong
     *         size or contains a duplicate, or if any text fails validation
     */
    LeadProfile {
        priorities = pair(priorities);
        interests = pair(interests);
        angle = clean(angle);
    }

    /**
     * Cleans two suggestions and compares them case-insensitively.
     *
     * @param items proposed priorities or interests
     * @return an immutable pair in the original order
     * @throws IllegalArgumentException if the list does not contain exactly two
     *         valid, distinct suggestions
     */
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

    /**
     * Checks a profile field before stripping surrounding whitespace.
     *
     * @param value text from the model
     * @return the cleaned single-line value
     * @throws IllegalArgumentException if the input is null, blank, longer than
     *         200 characters, spans multiple lines or contains square, curly or
     *         angle brackets
     */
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
