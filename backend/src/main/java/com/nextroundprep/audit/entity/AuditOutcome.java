package com.nextroundprep.audit.entity;

/** Whether the audited action was allowed to happen. */
public enum AuditOutcome {
    /** The action completed. */
    SUCCESS,

    /** The actor was permitted but the action failed. */
    FAILURE,

    /** The actor was refused — a failed login, or an authorisation denial. */
    DENIED
}
