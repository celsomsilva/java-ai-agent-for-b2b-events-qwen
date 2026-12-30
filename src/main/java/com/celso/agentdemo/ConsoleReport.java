package com.celso.agentdemo;

import java.io.PrintStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

final class ConsoleReport {

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern(
                    "dd MMM uuuu", Locale.ENGLISH
            );

    private static final int WIDTH = 76;

    private ConsoleReport() {}

    static void header(
            PrintStream out,
            Event event,
            Lead lead,
            AgentDemo.Score score
    ) {

        out.println();
        out.println(event.getName());

        out.printf(
                "%s  |  %s%n",
                DAY.format(event.getDate()),
                event.getLocation()
        );

        out.println("-".repeat(60));

        out.printf(
                "%s  |  %s at %s  |  %d employees%n",
                lead.getName(),
                lead.getRole(),
                lead.getCompany(),
                lead.getCompanySize()
        );

        out.printf(
                "%s  |  %d points  (%d role + %d company size)%n",
                score.qualification(),
                score.total(),
                score.role(),
                score.company()
        );

        out.flush();
    }

    static void details(
            PrintStream out,
            Event event,
            LeadQualification qualification,
            AgentDemo.Personalization result,
            List<Interaction> before,
            List<Interaction> after,
            Meeting meeting
    ) {

        LeadProfile p = result.profile();

        if (p != null) {

            out.println("\nSuggested talking points");

            row(out, "Business priorities", p.priorities().get(0));
            row(out, "", p.priorities().get(1));

            row(out, "Key interests", p.interests().get(0));
            row(out, "", p.interests().get(1));

            row(out, "Opening question", p.angle());
        }

        if (result.warning() != null) {

            out.println(
                    p == null
                            ? "\nProfile unavailable"
                            : "\nPersonalization skipped"
            );

            wrap(out, "  ", result.warning());
        }

        out.println(
                result.warning() == null
                        ? "\nPersonalized invitation"
                        : "\nBasic invitation (template)"
        );

        before.get(0)
                .getMessage()
                .lines()
                .forEach(line -> wrap(out, "  ", line));

        out.printf(
                "%nSimulated timeline  |  Lead #%d%n",
                meeting.getLeadId()
        );

        before.forEach(item -> interaction(out, item));

        row(
                out,
                DAY.format(event.getDate()),
                "Event attendance"
        );

        after.forEach(item -> interaction(out, item));

        row(
                out,
                DAY.format(meeting.getDateTime()),
                "Meeting at " + meeting.getDateTime().toLocalTime()
        );

        out.println("\nNext step");

        out.println("  " + switch (qualification) {

            case HOT ->
                    "Prepare a product demonstration for the meeting.";

            case WARM ->
                    "Share relevant material ahead of the meeting.";

            case COLD ->
                    "Review the lead's interests before the meeting.";
        });
    }

    private static void interaction(
            PrintStream out,
            Interaction item
    ) {

        String label = switch (item.getType()) {

            case "INVITATION" ->
                    "Invitation";

            case "REMINDER_7_DAYS" ->
                    "One-week reminder";

            case "REMINDER_1_DAY" ->
                    "One-day reminder";

            case "THANK_YOU" ->
                    "Thank-you message";

            case "FOLLOW_UP" ->
                    "Follow-up";

            case "MEETING_INVITATION" ->
                    "Meeting invitation";

            default -> item.getType();
        };

        row(out, DAY.format(item.getTimestamp()), label);
    }

    private static void row(
            PrintStream out,
            String label,
            String text
    ) {

        wrap(out, "  %-21s".formatted(label), text);
    }

    private static void wrap(
            PrintStream out,
            String prefix,
            String text
    ) {

        if (text.isBlank()) {
            out.println();
            return;
        }

        int start = prefix.length();

        StringBuilder line = new StringBuilder(prefix);

        for (String word : text.strip().split("\\s+")) {

            if (line.length() > start
                    && line.length() + 1 + word.length() > WIDTH) {

                out.println(line);

                line = new StringBuilder(" ".repeat(start));
            }

            if (line.length() > start) {
                line.append(' ');
            }

            line.append(word);
        }

        out.println(line);
    }
}
