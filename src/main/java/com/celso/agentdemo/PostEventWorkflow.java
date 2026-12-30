package com.celso.agentdemo;

import java.time.LocalDateTime;

import java.util.List;



/** Records the simulated contacts that follow event attendance. */
public class PostEventWorkflow {

    /**
     * Records a thank-you message, a follow-up and a meeting invitation in one
     * run. Their timestamps fall at 09:00 on days one, three and seven after
     * the event. The caller schedules the meeting separately.
     *
     * @param db destination for the three contacts
     * @param leadId ID returned when the lead was saved
     * @param event reference date and name used in the thank-you message
     * @return the three contacts in chronological order
     * @throws RuntimeException if a contact cannot be stored
     */
    public List<Interaction> execute(
            DatabaseManager db,
            long leadId,
            Event event
    ) {

        LocalDateTime day = event.getDate().atTime(9, 0);

        List<Interaction> interactions = List.of(

                new Interaction(
                        leadId,
                        "THANK_YOU",
                        "Thank you for attending the "
                                + event.getName() + ".",
                        day.plusDays(1)
                ),

                new Interaction(
                        leadId,
                        "FOLLOW_UP",
                        "Which topics from the event would you like to explore?",
                        day.plusDays(3)
                ),

                new Interaction(
                        leadId,
                        "MEETING_INVITATION",
                        "Would you like to schedule a product demonstration?",
                        day.plusDays(7)
                )
        );

        interactions.forEach(db::saveInteraction);

        return interactions;
    }

}
