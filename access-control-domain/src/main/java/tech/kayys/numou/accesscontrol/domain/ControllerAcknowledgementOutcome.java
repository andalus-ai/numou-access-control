package tech.kayys.numou.accesscontrol.domain;

/** Normalized controller response; ACCEPTED is not proof of lock movement or door opening. */
public enum ControllerAcknowledgementOutcome {
    ACCEPTED,
    REJECTED
}
