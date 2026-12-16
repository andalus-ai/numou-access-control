package tech.kayys.numou.accesscontrol.domain;

/** Stable machine-readable reasons; never encode secrets or personal data here. */
public enum AccessDecisionReasonCode {
    POLICY_GRANTED,
    POLICY_DISABLED,
    POLICY_NOT_YET_VALID,
    POLICY_EXPIRED,
    TENANT_MISMATCH,
    ACCESS_POINT_MISMATCH,
    ACCESS_POINT_NOT_ACTIVE,
    ASSIGNMENT_NOT_EFFECTIVE,
    ASSIGNMENT_SCOPE_NOT_MATCHED,
    CREDENTIAL_TYPE_NOT_ALLOWED,
    SUBJECT_NOT_ALLOWED,
    DIRECTION_NOT_ALLOWED,
    MISSING_CONTEXT,
    STALE_CONTEXT,
    EVALUATION_CONTEXT_INVALID
}
