package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import static org.junit.jupiter.api.Assertions.*;

class FacilityTest {
    private final TenantId tenantId = TenantId.generate();

    @Test
    void buildsValidBuildingFloorZoneRoomHierarchy() {
        Facility facility = Facility.draft(tenantId, " HQ ");
        SpaceId buildingId = SpaceId.generate();
        SpaceId floorId = SpaceId.generate();
        SpaceId zoneId = SpaceId.generate();
        SpaceId roomId = SpaceId.generate();

        facility = facility.registerSpace(new Space(buildingId, "Building A", SpaceType.BUILDING, null));
        facility = facility.registerSpace(new Space(floorId, "Level 1", SpaceType.FLOOR, buildingId));
        facility = facility.registerSpace(new Space(zoneId, "East Wing", SpaceType.ZONE, floorId));
        facility = facility.registerSpace(new Space(roomId, "Meeting Room", SpaceType.ROOM, zoneId));

        assertEquals("HQ", facility.name());
        assertEquals(4, facility.spaces().size());
        assertEquals(zoneId, facility.requireSpace(roomId).parentId());
    }

    @Test
    void rejectsMissingParentAndInvalidParentType() {
        Facility emptyFacility = Facility.draft(tenantId, "HQ");
        assertThrows(IllegalArgumentException.class,
            () -> emptyFacility.registerSpace(new Space(SpaceId.generate(), "Room", SpaceType.ROOM, SpaceId.generate())));

        SpaceId building = SpaceId.generate();
        Facility facility = emptyFacility.registerSpace(new Space(building, "Building", SpaceType.BUILDING, null));
        Facility finalFacility = facility;
        assertThrows(IllegalArgumentException.class,
            () -> finalFacility.registerSpace(new Space(SpaceId.generate(), "Room", SpaceType.ROOM, building)));
    }

    @Test
    void preventsCyclesAndInvalidBuildingMoves() {
        Facility facility = Facility.draft(tenantId, "HQ");
        SpaceId building = SpaceId.generate();
        SpaceId floor = SpaceId.generate();
        SpaceId zone = SpaceId.generate();
        facility = facility.registerSpace(new Space(building, "Building", SpaceType.BUILDING, null));
        facility = facility.registerSpace(new Space(floor, "Floor", SpaceType.FLOOR, building));
        facility = facility.registerSpace(new Space(zone, "Zone", SpaceType.ZONE, floor));

        Facility finalFacility = facility;
        assertThrows(IllegalArgumentException.class, () -> finalFacility.moveSpace(floor, zone));
        assertThrows(IllegalArgumentException.class, () -> finalFacility.moveSpace(building, floor));
    }

    @Test
    void lifecycleAndArchiveRulesAreEnforcedWithoutMutatingOriginal() {
        Facility emptyDraft = Facility.draft(tenantId, "HQ");
        assertThrows(IllegalStateException.class, emptyDraft::activate);
        Facility draft = emptyDraft.registerSpace(
            new Space(SpaceId.generate(), "Building A", SpaceType.BUILDING, null));
        Facility active = draft.activate();
        Facility suspended = active.suspend();
        Facility archived = suspended.archive();

        assertEquals(FacilityStatus.DRAFT, draft.status());
        assertEquals(FacilityStatus.ACTIVE, active.status());
        assertEquals(FacilityStatus.SUSPENDED, suspended.status());
        assertEquals(FacilityStatus.ARCHIVED, archived.status());
        assertThrows(IllegalStateException.class,
            () -> archived.registerSpace(new Space(SpaceId.generate(), "Building", SpaceType.BUILDING, null)));
    }

    @Test
    void returnedSpaceMapIsImmutable() {
        Facility facility = Facility.draft(tenantId, "HQ");
        assertThrows(UnsupportedOperationException.class, () -> facility.spaces().clear());
    }
}
