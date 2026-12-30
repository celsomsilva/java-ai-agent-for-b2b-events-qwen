package com.celso.agentdemo;

import java.time.LocalDateTime;



import java.util.List;

/** Records the simulated invitation and reminders for one lead. */
public class PreEventWorkflow {

    /**
     * Dates the invitation 30 days before the event and the reminders seven
     * days and one day before it. All three entries use 09:00 local time.
     * The simulation stores all three messages in one run without sending them.
     *
     * @param db destination for the three contacts
     * @param leadId ID returned when the lead was saved
     * @param event reference date and event name for the reminders
     * @param invitation complete invitation text, personalized or from the template
     * @return the three contacts in chronological order
     * @throws RuntimeException if a contact cannot be stored
     */
    public List<Interaction> execute(
            DatabaseManager db,
            long leadId,
            Event event,
            String invitation
    ) {

        LocalDateTime day = event.getDate().atTime(9, 0);

        List<Interaction> interactions = List.of(

                new Interaction(
                        leadId,
                        "INVITATION",
                        invitation,
                        day.minusDays(30)
                ),

                new Interaction(
                        leadId,
                        "REMINDER_7_DAYS",
                        event.getName() + " starts in one week.",
                        day.minusDays(7)
                ),

                new Interaction(
                        leadId,
                        "REMINDER_1_DAY",
                        event.getName() + " starts tomorrow.",
                        day.minusDays(1)
                )
        );

        interactions.forEach(db::saveInteraction);

        return interactions;
    }

}
