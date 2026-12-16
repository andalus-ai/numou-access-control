package tech.kayys.numou.accesscontrol.domain;

/** Authorization result; GRANTED permits an actuation request, not proof of entry. */
public enum AccessDecisionOutcome { GRANTED, DENIED, INDETERMINATE }
