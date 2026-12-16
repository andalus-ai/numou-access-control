package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/**
 * Explicit physical scope of an assignment. Factories validate the supplied
 * authoritative aggregate snapshot; application services must revalidate it
 * transactionally when persisting or evaluating the assignment.
 */
public sealed interface AccessScope permits AccessScope.FacilityScope, AccessScope.SpaceScope,
        AccessScope.AccessPointScope {
    FacilityId facilityId();

    record FacilityScope(FacilityId facilityId) implements AccessScope {
        public FacilityScope { Objects.requireNonNull(facilityId, "Facility id must not be null"); }
    }

    record SpaceScope(FacilityId facilityId, SpaceId spaceId) implements AccessScope {
        public SpaceScope {
            Objects.requireNonNull(facilityId, "Facility id must not be null");
            Objects.requireNonNull(spaceId, "Space id must not be null");
        }
    }

    record AccessPointScope(FacilityId facilityId, AccessPointId accessPointId) implements AccessScope {
        public AccessPointScope {
            Objects.requireNonNull(facilityId, "Facility id must not be null");
            Objects.requireNonNull(accessPointId, "Access point id must not be null");
        }
    }

    static FacilityScope facility(Facility facility) {
        Objects.requireNonNull(facility, "Facility must not be null");
        if (facility.status() != FacilityStatus.ACTIVE) {
            throw new IllegalArgumentException("Assignments require an active facility");
        }
        return new FacilityScope(facility.id());
    }

    static SpaceScope space(Facility facility, SpaceId spaceId) {
        Objects.requireNonNull(facility, "Facility must not be null");
        if (facility.status() != FacilityStatus.ACTIVE) {
            throw new IllegalArgumentException("Assignments require an active facility");
        }
        facility.requireSpace(spaceId);
        return new SpaceScope(facility.id(), spaceId);
    }

    static AccessPointScope accessPoint(AccessPoint accessPoint) {
        Objects.requireNonNull(accessPoint, "Access point must not be null");
        if (accessPoint.status() != AccessPointStatus.ACTIVE) {
            throw new IllegalArgumentException("Assignments require an active access point");
        }
        return new AccessPointScope(accessPoint.facilityId(), accessPoint.id());
    }
}
