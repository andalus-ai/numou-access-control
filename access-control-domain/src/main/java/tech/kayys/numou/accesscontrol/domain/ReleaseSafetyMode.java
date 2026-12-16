package tech.kayys.numou.accesscontrol.domain;

/**
 * Site-approved release behavior classification. This is configuration metadata,
 * not a command to override life-safety systems or a claim about actual hardware.
 */
public enum ReleaseSafetyMode { FAIL_SAFE, FAIL_SECURE, SITE_ENGINEERED, NOT_APPLICABLE }
