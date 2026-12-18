package com.kpssprep.planner;

public enum TaskStatus {
    PLANNED,
    DONE,
    SKIPPED,
    /** Başka bir güne taşındı; yeni görev carried_from_task_id ile buna işaret eder. */
    CARRIED_OVER
}
