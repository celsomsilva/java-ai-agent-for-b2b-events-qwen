package com.celso.agentdemo;

import java.util.List;
import java.util.Objects;

/**
 * PromptBuilder
 *
 * Responsible for constructing a textual prompt from a sequence
 * of structured messages.
 *
 * This class isolates prompt formatting logic from transport,
 * execution, and model-specific concerns, allowing prompt
 * construction to be tested independently.
 */
public final class PromptBuilder {



    static String eventDate(Event event) {
        return java.time.format.DateTimeFormatter
                .ofPattern("MMMM d, uuuu", java.util.Locale.ENGLISH)
                .format(event.getDate());
    }

    private static String context(Lead lead, Event event) {
        return """
                Event: %s
                Date: %s
                Location: %s
                Role: %s
                Company: %s
                Employees: %d
                """.formatted(
                        event.getName(),
                        eventDate(event),
                        event.getLocation(),
                        lead.getRole(),
                        lead.getCompany(),
                        lead.getCompanySize()
                );
    }

    static List<Message> profile(Lead lead, Event event) {

        return List.of(
                new Message(
                        "system",
                        "You advise a cybersecurity event organizer. "
                        + "Write in plain English."
                ),

                new Message(
                        "user",
                        context(lead, event) + """
                        Suggest topics connected to daily work in this industry.
                        For healthcare, consider patient records and continuity of care.
                        Return a JSON object with these fields:
                        priorities: two different business goals, 4 to 9 words each.
                        interests: two specific cybersecurity practices, 3 to 7 words each.
                        angle: one short question about an operational trade-off.
                        Do not claim the company has specific problems.
                        """
                )
        );
    }

    static String opening(Lead lead) {
        return "We could explore how "
                + lead.getCompany() + " can ";
    }

    static List<Message> invitation(
            Lead lead,
            Event event,
            LeadProfile profile
    ) {

        return List.of(
                new Message(
                        "system",
                        "You write concise invitations in plain English."
                ),

                new Message(
                        "user",
                        context(lead, event) + """
                        Topic: %s
                        Complete this sentence: "%s..."
                        Mention a daily task. Use fewer than 18 words.
                        Return only the full sentence, ending with a period.
                        """.formatted(
                                profile.interests().get(0),
                                opening(lead)
                        )
                )
        );
    }

    /**
     * Utility class.
     */
    private PromptBuilder() {
        throw new UnsupportedOperationException(
                "Utility class"
        );
    }

    /**
     * Builds a textual prompt from a list of messages.
     *
     * @param messages conversation messages
     * @return formatted prompt
     */
	public static String build(List<Message> messages) {

	    StringBuilder sb = new StringBuilder();

	    for (Message message : messages) {

		sb.append(message.content())
		  .append("\n\n");
	    }

	    return sb.toString();
	}

    /**
     * Capitalizes the first character of a string.
     */
    private static String cap(
            String value
    ) {

        if (value == null || value.isBlank()) {
            return "Unknown";
        }

        return value.substring(0, 1)
                .toUpperCase()
                + value.substring(1);
    }
}
