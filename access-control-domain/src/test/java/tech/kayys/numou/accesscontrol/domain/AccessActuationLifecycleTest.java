package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AccessActuationLifecycleTest {
    private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");

    private AccessDecisionAudit grantedAudit() {
        TenantId tenant = TenantId.generate();
        AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());
        Facility facility = Facility.draft(tenant, "HQ")
            .registerSpace(new Space(SpaceId.generate(), "Lobby", SpaceType.ROOM, null)).activate();
        AccessPoint point = AccessPoint.draft(facility.id(),
            facility.spaces().keySet().iterator().next(), "Front door", AccessPointType.DOOR,
            AccessDirection.BIDIRECTIONAL, ReleaseSafetyMode.SITE_ENGINEERED).activate();
        Credential credential = Credential.provisioned(tenant, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://opaque/card"), NOW.minusSeconds(60), END).activate(NOW);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, credential,
            AccessScope.accessPoint(point), NOW.minusSeconds(30), END).activate(credential, NOW);
        AccessPolicy policy = AccessPolicy.active(tenant, point.id(), 1, NOW.minusSeconds(1), END,
            Set.of(CredentialType.PHYSICAL_CARD), Set.of(AccessDirection.ENTRY), Set.of(subject));
        AccessEvaluationInput input = new AccessEvaluationInput(tenant, NOW, assignment, credential,
            point, AccessDirection.ENTRY, EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH);
        AccessDecision decision = new AccessPolicyEvaluator().evaluate(policy, input);
        return AccessDecisionAudit.from(AccessDecisionAuditId.generate(), decision, input,
            "corr-1", "idem-1", "snapshot-ref", "scope-ref");
    }

    @Test void createsActuationOnlyFromGrantedDecisionAndPreservesAuditCorrelation() {
        AccessDecisionAudit audit = grantedAudit();
        AccessActuationRequest request = AccessActuationRequest.release(ActuationRequestId.generate(),
            audit, AccessDeviceId.generate(), "corr-1", "idem-1", NOW.plusSeconds(1));
        assertEquals(audit.tenantId(), request.tenantId());
        assertEquals(audit.id(), request.decisionAuditId());
        assertEquals(audit.accessPointId(), request.accessPointId());
        assertEquals(ActuationCommand.RELEASE_ACCESS, request.command());
    }

    @Test void rejectsMismatchedCorrelationAndRequestBeforeDecision() {
        AccessDecisionAudit audit = grantedAudit();
        assertThrows(IllegalArgumentException.class, () -> AccessActuationRequest.release(
            ActuationRequestId.generate(), audit, AccessDeviceId.generate(), "other", "idem-1", NOW));
        assertThrows(IllegalArgumentException.class, () -> AccessActuationRequest.release(
            ActuationRequestId.generate(), audit, AccessDeviceId.generate(), "corr-1", "idem-1",
            NOW.minusSeconds(1)));
    }

    @Test void acknowledgementMustMatchTenantRequestControllerAndCorrelation() {
        AccessDecisionAudit audit = grantedAudit();
        AccessDeviceId controller = AccessDeviceId.generate();
        AccessActuationRequest request = AccessActuationRequest.release(ActuationRequestId.generate(),
            audit, controller, "corr-1", "idem-1", NOW.plusSeconds(1));
        ControllerAcknowledgement ack = new ControllerAcknowledgement("vendor-event-1",
            audit.tenantId(), request.id(), controller, ControllerAcknowledgementOutcome.ACCEPTED,
            "corr-1", NOW.plusSeconds(2), NOW.plusSeconds(3));
        assertDoesNotThrow(() -> ack.validateAgainst(request));

        ControllerAcknowledgement wrongController = new ControllerAcknowledgement("vendor-event-2",
            audit.tenantId(), request.id(), AccessDeviceId.generate(),
            ControllerAcknowledgementOutcome.ACCEPTED, "corr-1", NOW.plusSeconds(2), NOW.plusSeconds(3));
        assertThrows(IllegalArgumentException.class, () -> wrongController.validateAgainst(request));
    }

    @Test void observationKeepsLockAndDoorStateIndependentAndAllowsUnknown() {
        AccessPointObservation observation = new AccessPointObservation("sensor-event-1",
            TenantId.generate(), AccessPointId.generate(), AccessDeviceId.generate(),
            LockActuatorState.UNKNOWN, DoorContactState.OPEN, NOW, NOW.plusSeconds(2));
        assertEquals(LockActuatorState.UNKNOWN, observation.lockState());
        assertEquals(DoorContactState.OPEN, observation.doorState());
    }

    @Test void rejectsReceiptTimestampBeforeSourceEvent() {
        assertThrows(IllegalArgumentException.class, () -> new AccessPointObservation("event",
            TenantId.generate(), AccessPointId.generate(), AccessDeviceId.generate(),
            LockActuatorState.LOCKED, DoorContactState.CLOSED, NOW, NOW.minusSeconds(1)));
    }
}
