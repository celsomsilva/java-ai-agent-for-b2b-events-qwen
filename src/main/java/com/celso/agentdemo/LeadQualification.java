package com.celso.agentdemo;
/** Priority assigned to a lead from its role and company size scores. */
public enum LeadQualification {
    /** Total below the warm threshold. */
    COLD,
    /** Total at or above the warm threshold and below the hot threshold. */
    WARM,
    /** Total at or above the hot threshold. */
    HOT
}
