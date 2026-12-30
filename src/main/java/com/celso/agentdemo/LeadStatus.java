package com.celso.agentdemo;

/**
 * Workflow stages available for a lead. The simulation saves the lead as
 * {@link #QUALIFIED} and changes it to {@link #MEETING_SCHEDULED} when the
 * meeting is recorded. Individual contacts have their own history.
 */
public enum LeadStatus {

    /** Contact details recorded. */
    CAPTURED,

    /** Additional profile information obtained. */
    ENRICHED,

    /** Lead scored and assigned a qualification. */
    QUALIFIED,

    /** Event invitation sent. */
    INVITED,

    /** Attendance confirmed by the lead. */
    CONFIRMED,

    /** Lead attended the event. */
    ATTENDED,

    /** Post-event follow-up in progress. */
    FOLLOW_UP,

    /** A sales meeting has been scheduled. */
    MEETING_SCHEDULED,

    /** Lead disengaged or was disqualified. */
    LOST
}
