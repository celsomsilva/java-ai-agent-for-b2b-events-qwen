package com.celso.agentdemo;

/** A single chat turn with its role and text preserved as separate fields. */
public class Message {

    /** Trimmed role sent to the chat endpoint. */
    private final String role;
    /** Trimmed message text. */
    private final String content;

    /**
     * Creates a message and trims both fields.
     *
     * @param role chat role, such as {@code system} or {@code user}
     * @param content instructions or input for this turn
     * @throws IllegalArgumentException if either field is null or blank
     */
    public Message(
            String role,
            String content
    ) {

        /*
         * Basic validation to prevent invalid
         * prompts from being generated.
         */
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException(
                    "role cannot be null or blank"
            );
        }

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "content cannot be null or blank"
            );
        }

        this.role = role.trim();
        this.content = content.trim();
    }

    /** {@return the trimmed chat role} */
    public String role() {
        return role;
    }

    /** {@return the trimmed message text} */
    public String content() {
        return content;
    }
}
