package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AccessAssignmentTest {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");
    private final TenantId tenant = TenantId.generate();
    private final AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());

    private Facility activeFacility() {
        Facility draft = Facility.draft(tenant, "HQ")
            .registerSpace(new Space(SpaceId.generate(), "Building", SpaceType.BUILDING, null));
        return draft.activate();
    }

    private Credential activeCredential() {
        return Credential.provisioned(tenant, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://credential/opaque"), START, END).activate(START);
    }

    @Test
    void assignsCredentialToFacilitySpaceAndAccessPointScopes() {
        Facility facility = activeFacility();
        Credential credential = activeCredential();
        AccessAssignment facilityGrant = AccessAssignment.provisioned(tenant, credential,
            AccessScope.facility(facility), START, END);
        AccessAssignment spaceGrant = AccessAssignment.provisioned(tenant, credential,
            AccessScope.space(facility, facility.spaces().keySet().iterator().next()), START, END);

        AccessPoint point = AccessPoint.draft(facility.id(), facility.spaces().keySet().iterator().next(),
            "Main door", AccessPointType.DOOR, AccessDirection.BIDIRECTIONAL,
            ReleaseSafetyMode.SITE_ENGINEERED).activate();
        AccessAssignment pointGrant = AccessAssignment.provisioned(tenant, credential,
            AccessScope.accessPoint(point), START, END);

        assertInstanceOf(AccessScope.FacilityScope.class, facilityGrant.scope());
        assertInstanceOf(AccessScope.SpaceScope.class, spaceGrant.scope());
        assertInstanceOf(AccessScope.AccessPointScope.class, pointGrant.scope());
    }

    @Test
    void activationRequiresMatchingActiveCredentialAndValidity() {
        Credential provisioned = Credential.provisioned(tenant, subject, CredentialType.PIN,
            new CredentialMaterialRef("vault://pin/opaque"), START, END);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, provisioned,
            AccessScope.facility(activeFacility()), START, END);
        assertThrows(IllegalStateException.class, () -> assignment.activate(provisioned, START));
        Credential active = provisioned.activate(START);
        AccessAssignment enabled = assignment.activate(active, START);
        assertTrue(enabled.isEffectiveAt(START, active));
        assertFalse(assignment.isEffectiveAt(START, active));
        assertThrows(IllegalStateException.class, () -> enabled.activate(active, START));
    }

    @Test
    void rejectsTenantMismatchAndCredentialMismatch() {
        Credential credential = activeCredential();
        assertThrows(IllegalArgumentException.class, () -> AccessAssignment.provisioned(
            AccessAssignmentId.generate(), TenantId.generate(), credential,
            AccessScope.facility(activeFacility()), START, END));

        Credential other = Credential.provisioned(tenant, subject, CredentialType.PIN,
            new CredentialMaterialRef("vault://other"), START, END).activate(START);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, credential,
            AccessScope.facility(activeFacility()), START, END);
        assertFalse(assignment.isEffectiveAt(START, other));
        assertThrows(IllegalStateException.class, () -> assignment.activate(other, START));
    }

    @Test
    void validatesScopeAndValidity() {
        Facility facility = activeFacility();
        assertThrows(IllegalArgumentException.class,
            () -> AccessScope.space(facility, SpaceId.generate()));
        assertThrows(IllegalArgumentException.class, () -> AccessScope.facility(Facility.draft(tenant, "Draft")));

        Credential credential = activeCredential();
        assertThrows(IllegalArgumentException.class, () -> AccessAssignment.provisioned(tenant, credential,
            AccessScope.facility(facility), START.minusSeconds(1), END));
        assertThrows(IllegalArgumentException.class, () -> AccessAssignment.provisioned(tenant, credential,
            AccessScope.facility(facility), START, END.plusSeconds(1)));
    }

    @Test
    void lifecycleIsImmutableAndTerminal() {
        Credential credential = activeCredential();
        AccessAssignment draft = AccessAssignment.provisioned(tenant, credential,
            AccessScope.facility(activeFacility()), START, END);
        AccessAssignment active = draft.activate(credential, START);
        AccessAssignment suspended = active.suspend();
        AccessAssignment revoked = suspended.revoke();

        assertEquals(AccessAssignmentStatus.PROVISIONED, draft.status());
        assertEquals(AccessAssignmentStatus.ACTIVE, active.status());
        assertEquals(AccessAssignmentStatus.SUSPENDED, suspended.status());
        assertEquals(AccessAssignmentStatus.REVOKED, revoked.status());
        assertThrows(IllegalStateException.class, revoked::revoke);
    }
}
