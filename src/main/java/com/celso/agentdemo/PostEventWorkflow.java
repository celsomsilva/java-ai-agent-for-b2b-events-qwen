package com.celso.agentdemo;

import java.time.LocalDateTime;

import java.util.List;



public class PostEventWorkflow {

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
