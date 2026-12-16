package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AccessDecisionAuditTest {
    private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");

    private record Fixture(AccessDecision decision, AccessEvaluationInput input) {}

    private Fixture grantedFixture() {
        TenantId tenant = TenantId.generate();
        AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());
        Facility facility = Facility.draft(tenant, "HQ")
            .registerSpace(new Space(SpaceId.generate(), "Building", SpaceType.BUILDING, null)).activate();
        AccessPoint point = AccessPoint.draft(facility.id(), facility.spaces().keySet().iterator().next(),
            "Main entrance", AccessPointType.DOOR, AccessDirection.BIDIRECTIONAL,
            ReleaseSafetyMode.SITE_ENGINEERED).activate();
        Credential credential = Credential.provisioned(tenant, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://opaque/card"), NOW.minusSeconds(60), END).activate(NOW);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, credential,
            AccessScope.accessPoint(point), NOW.minusSeconds(30), END).activate(credential, NOW);
        AccessPolicy policy = AccessPolicy.active(tenant, point.id(), 2, NOW.minusSeconds(10), END,
            Set.of(CredentialType.PHYSICAL_CARD), Set.of(AccessDirection.ENTRY), Set.of(subject));
        AccessEvaluationInput input = new AccessEvaluationInput(tenant, NOW, assignment, credential,
            point, AccessDirection.ENTRY, EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH);
        return new Fixture(new AccessPolicyEvaluator().evaluate(policy, input), input);
    }

    @Test void capturesDecisionReferencesAndProvenanceWithoutSecretMaterial() {
        Fixture f = grantedFixture();
        AccessDecisionAudit audit = AccessDecisionAudit.from(AccessDecisionAuditId.generate(),
            f.decision(), f.input(), "corr-123", "idem-456", "snapshot-789", "topology-proof-1");
        assertEquals(f.input().tenantId(), audit.tenantId());
        assertEquals(f.input().assignment().id(), audit.assignmentId());
        assertEquals(f.input().credential().id(), audit.credentialId());
        assertEquals(f.input().accessPoint().id(), audit.accessPointId());
        assertEquals(2, audit.policyVersion());
        assertEquals(EvaluationContextFreshness.FRESH, audit.contextFreshness());
        assertNull(audit.actuationRequestRef());
    }

    @Test void actuationIsASeparateReferenceAndOnlyFollowsGrant() {
        Fixture f = grantedFixture();
        AccessDecisionAudit audit = AccessDecisionAudit.from(AccessDecisionAuditId.generate(),
            f.decision(), f.input(), "corr", "idem", null, null);
        AccessDecisionAudit linked = audit.withActuationRequest("actuation-1");
        assertEquals("actuation-1", linked.actuationRequestRef());
        assertNull(audit.actuationRequestRef());
    }

    @Test void rejectsActuationForDeniedOrIndeterminateDecisions() {
        Fixture f = grantedFixture();
        AccessDecision denied = new AccessDecision(f.decision().policyId(), f.decision().policyVersion(),
            AccessDecisionOutcome.DENIED, AccessDecisionReasonCode.SUBJECT_NOT_ALLOWED, NOW);
        AccessDecisionAudit audit = AccessDecisionAudit.from(AccessDecisionAuditId.generate(),
            denied, f.input(), "corr", "idem", null, null);
        assertThrows(IllegalStateException.class, () -> audit.withActuationRequest("actuation-2"));
    }

    @Test void rejectsInvalidAuditMetadataAndInconsistentOutcome() {
        Fixture f = grantedFixture();
        assertThrows(IllegalArgumentException.class, () -> AccessDecisionAudit.from(
            AccessDecisionAuditId.generate(), f.decision(), f.input(), " ", "idem", null, null));
        assertThrows(IllegalArgumentException.class, () -> new AccessDecisionAudit(
            AccessDecisionAuditId.generate(), f.input().tenantId(), "corr", "idem",
            f.decision().policyId(), 2, null, null, null, AccessDecisionOutcome.DENIED,
            AccessDecisionReasonCode.POLICY_GRANTED, NOW, EvaluationContextFreshness.FRESH,
            AssignmentScopeResolution.MATCH, null, null, null));
    }
}
