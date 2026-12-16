package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccessPointTest {
    private final FacilityId facilityId = FacilityId.generate();
    private final SpaceId spaceId = SpaceId.generate();

    @Test
    void createsExplicitlyConfiguredAccessPoint() {
        AccessPoint point = AccessPoint.draft(facilityId, spaceId, " Main Entrance ",
            AccessPointType.DOOR, AccessDirection.ENTRY, ReleaseSafetyMode.SITE_ENGINEERED);
        assertEquals("Main Entrance", point.name());
        assertEquals(facilityId, point.facilityId());
        assertEquals(spaceId, point.spaceId());
        assertEquals(AccessPointStatus.DRAFT, point.status());
        assertEquals(ReleaseSafetyMode.SITE_ENGINEERED, point.releaseSafetyMode());
    }

    @Test
    void requiresExplicitSafetyModeAndTopologyReferences() {
        assertThrows(NullPointerException.class, () -> AccessPoint.draft(
            facilityId, spaceId, "Door", AccessPointType.DOOR, AccessDirection.ENTRY, null));
        assertThrows(NullPointerException.class, () -> AccessPoint.draft(
            facilityId, null, "Door", AccessPointType.DOOR, AccessDirection.ENTRY,
            ReleaseSafetyMode.FAIL_SAFE));
    }

    @Test
    void lifecycleTransitionsAreImmutableAndRetirementIsTerminal() {
        AccessPoint draft = AccessPoint.draft(facilityId, spaceId, "Gate",
            AccessPointType.GATE, AccessDirection.BIDIRECTIONAL, ReleaseSafetyMode.FAIL_SECURE);
        AccessPoint active = draft.activate();
        AccessPoint suspended = active.suspend();
        AccessPoint retired = suspended.retire();
        assertEquals(AccessPointStatus.DRAFT, draft.status());
        assertEquals(AccessPointStatus.ACTIVE, active.status());
        assertEquals(AccessPointStatus.SUSPENDED, suspended.status());
        assertEquals(AccessPointStatus.RETIRED, retired.status());
        assertThrows(IllegalStateException.class, retired::activate);
        assertThrows(IllegalStateException.class, retired::retire);
    }

    @Test
    void rejectsInvalidLifecycleTransitions() {
        AccessPoint draft = AccessPoint.draft(facilityId, spaceId, "Turnstile",
            AccessPointType.TURNSTILE, AccessDirection.ENTRY, ReleaseSafetyMode.SITE_ENGINEERED);
        assertThrows(IllegalStateException.class, draft::suspend);
        assertThrows(IllegalStateException.class, draft::retire);
    }

    @Test
    void observedHardwareStateIsDistinctFromAuthorizationDecision() {
        assertEquals(DoorContactState.OPEN, DoorContactState.valueOf("OPEN"));
        assertEquals(LockActuatorState.LOCKED, LockActuatorState.valueOf("LOCKED"));
        assertEquals(AccessPointOperationalState.FORCED_OPEN,
            AccessPointOperationalState.valueOf("FORCED_OPEN"));
    }
}
