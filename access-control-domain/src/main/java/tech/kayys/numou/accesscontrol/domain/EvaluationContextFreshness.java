package tech.kayys.numou.accesscontrol.domain;

/** Freshness assessment supplied by the trusted application boundary. */
public enum EvaluationContextFreshness {
    FRESH,
    STALE,
    UNKNOWN
}
