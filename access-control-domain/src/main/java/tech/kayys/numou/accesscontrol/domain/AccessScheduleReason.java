package tech.kayys.numou.accesscontrol.domain;

/** Schedule evaluation result with explicit indeterminate handling. */
public enum AccessScheduleReason { ALLOWED, OUTSIDE_WINDOW, MISSING_TIME_ZONE, FACILITY_MISMATCH }
