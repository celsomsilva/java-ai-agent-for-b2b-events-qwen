package com.celso.agentdemo;

import java.time.LocalDateTime;


/** One message in a lead's simulated contact history. */
public class Interaction {

    /** Database ID of the recipient. */
    private final long leadId;

    /** Workflow code for this contact. */
    private final String type;

    /** Full message stored in the contact history. */
    private final String message;

    /** Simulated time of contact. */
    private final LocalDateTime timestamp;

    /**
     * Creates a contact for the simulated timeline.
     *
     * @param leadId database ID of the recipient
     * @param type workflow code, such as {@code REMINDER_7_DAYS}
     * @param message full text of the contact
     * @param timestamp local date and time assigned by the workflow
     */
    public Interaction(
            long leadId,
            String type,
            String message,
            LocalDateTime timestamp
    ) {

        this.leadId = leadId;
        this.type = type;
        this.message = message;
        this.timestamp = timestamp;
    }

    /** {@return the database ID of the recipient} */
    public long getLeadId() {
        return leadId;
    }

    /** {@return the workflow code for this contact} */
    public String getType() {
        return type;
    }

    /** {@return the full message text} */
    public String getMessage() {
        return message;
    }

    /** {@return the simulated date and time of contact} */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
  
  
}
