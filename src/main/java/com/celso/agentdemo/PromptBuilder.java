package com.celso.agentdemo;

import java.util.List;
import java.util.Objects;

/**
 * Builds separate chat prompts for business priorities and the invitation.
 * Only the invitation prompt includes the event details.
 */
public final class PromptBuilder {



    /**
     * Formats a date in English for both the prompt and the invitation.
     *
     * @param event source of the date
     * @return date in the form {@code January 21, 2027}
     */
    static String eventDate(Event event) {
        return java.time.format.DateTimeFormatter
                .ofPattern("MMMM d, uuuu", java.util.Locale.ENGLISH)
                .format(event.getDate());
    }

    /**
     * Combines event details with the recipient's job title and employer data.
     *
     * @param lead source of the role, company and employee count
     * @param event source of the name, date and location
     * @return labeled lines for the invitation prompt
     */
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



    /**
     * Asks for business priorities, security interests and an opening question.
     * The model receives the lead's role and company details without event data.
     *
     * @param lead person whose business context guides the suggestions
     * @return system instructions followed by the user request for a JSON profile
     */
    static List<Message> profile(Lead lead) {
        return List.of(
                new Message("system",
                        "You are a cybersecurity consultant advising business executives. "
                        + "Write in plain English."),
                new Message("user", """
                        Role: %s
                        Company: %s
                        Employees: %d

                        Focus on everyday business operations.
                        For healthcare, consider patient safety,
                        medical devices and clinical workflows.

                        Return a JSON object with:
                        priorities: two distinct business goals, 4 to 9 words each.
                        interests: two cybersecurity practices, 3 to 7 words each.
                        angle: one short question about balancing security
                        with operational efficiency, ending with a question mark.

                        Avoid numbered lists and generic statements.
                        Do not assume the company has specific problems.
                        """.formatted(
                                lead.getRole(),
                                lead.getCompany(),
                                lead.getCompanySize()))
        );
    }


    /**
     * Builds the company-specific prefix shared by the prompt and the reply validator.
     *
     * @param lead source of the company name
     * @return required sentence opening, including its trailing space
     */
    static String opening(Lead lead) {
        return "We could explore how "
                + lead.getCompany() + " can ";
    }

    /**
     * Asks for one sentence about a daily task related to the first interest.
     * Java supplies the greeting, event details and closing in the final invitation.
     *
     * @param lead recipient whose company appears in the sentence
     * @param event event described in the prompt
     * @param profile validated source of the topic
     * @return system and user messages for the second model request
     */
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
     * Prevents instantiation of this utility class.
     *
     * @throws UnsupportedOperationException whenever invoked
     */
    private PromptBuilder() {
        throw new UnsupportedOperationException(
                "Utility class"
        );
    }

	/**
	 * Concatenates message contents for plain-text use. Each message contributes
	 * two trailing line feeds. The chat client sends roles separately.
	 *
	 * @param messages conversation in reading order
	 * @return text without role labels, or an empty string for an empty list
	 * @throws NullPointerException if the list or any message is null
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
     * Capitalizes the first character using the default locale.
     *
     * @param value text to capitalize
     * @return capitalized text, or {@code "Unknown"} for null or blank input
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
