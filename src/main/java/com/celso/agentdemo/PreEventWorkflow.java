package com.celso.agentdemo;

import java.time.LocalDateTime;



import java.util.List;

public class PreEventWorkflow {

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
