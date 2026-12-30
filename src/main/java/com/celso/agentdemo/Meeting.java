package com.celso.agentdemo;

import java.time.LocalDateTime;

/** A sales appointment and its status for one lead. */
public class Meeting {

    /** ID of the lead associated with the meeting. */
    private final long leadId;

    /** Local start time of the appointment. */
    private final LocalDateTime dateTime;

    /** Meeting status stored independently of the lead status. */
    private final String status;

    /**
     * Creates a meeting for a lead. {@link DatabaseManager#scheduleMeeting(Meeting)}
     * checks the status when it saves the appointment and updates the lead.
     *
     * @param leadId database ID of the lead
     * @param dateTime local start date and time
     * @param status meeting status, such as {@code SCHEDULED}
     */
    public Meeting(
            long leadId,
            LocalDateTime dateTime,
            String status
    ) {

        this.leadId = leadId;
        this.dateTime = dateTime;
        this.status = status;
    }

    /** {@return the ID of the lead associated with this meeting} */
    public long getLeadId() {
        return leadId;
    }

    /** {@return the local start date and time} */
    public LocalDateTime getDateTime() {
        return dateTime;
    }

    /** {@return the status of the meeting} */
    public String getStatus() {
        return status;
    }
}
