package com.celso.agentdemo;

import java.time.LocalDate;

/** Event details used in invitations and as the reference for all simulated dates. */
public class Event {

    /** Event name shown in the report and messages. */
    private final String name;

    /** Calendar date of attendance. */
    private final LocalDate date;

    /** Location as it should appear in the invitation. */
    private final String location;

    /**
     * Defines the event used by both contact workflows.
     *
     * @param name event title
     * @param date date from which contact and meeting dates are calculated
     * @param location place displayed in the invitation
     */
    public Event(
            String name,
            LocalDate date,
            String location
    ) {

        this.name = name;
        this.date = date;
        this.location = location;
    }

    /** {@return the event title} */
    public String getName() {
        return name;
    }

    /** {@return the event date used to calculate the timeline} */
    public LocalDate getDate() {
        return date;
    }

    /** {@return the location as supplied for the invitation} */
    public String getLocation() {
        return location;
    }
}
