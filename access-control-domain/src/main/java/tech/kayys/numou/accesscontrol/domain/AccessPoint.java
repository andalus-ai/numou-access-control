package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/**
 * Immutable physical boundary associated with a logical space.
 * Reader/controller attachments and time-varying hardware observations are separate.
 */
public final class AccessPoint {
    private final AccessPointId id;
    private final FacilityId facilityId;
    private final SpaceId spaceId;
    private final String name;
    private final AccessPointType type;
    private final AccessDirection direction;
    private final ReleaseSafetyMode releaseSafetyMode;
    private final AccessPointStatus status;

    private AccessPoint(AccessPointId id, FacilityId facilityId, SpaceId spaceId,
                        String name, AccessPointType type, AccessDirection direction,
                        ReleaseSafetyMode releaseSafetyMode, AccessPointStatus status) {
        this.id = Objects.requireNonNull(id, "Access point id must not be null");
        this.facilityId = Objects.requireNonNull(facilityId, "Facility id must not be null");
        this.spaceId = Objects.requireNonNull(spaceId, "Space id must not be null");
        this.name = requireName(name);
        this.type = Objects.requireNonNull(type, "Access point type must not be null");
        this.direction = Objects.requireNonNull(direction, "Access direction must not be null");
        this.releaseSafetyMode = Objects.requireNonNull(releaseSafetyMode,
            "A site-reviewed release safety mode must be explicit");
        this.status = Objects.requireNonNull(status, "Access point status must not be null");
    }

    public static AccessPoint draft(AccessPointId id, FacilityId facilityId, SpaceId spaceId,
                                    String name, AccessPointType type, AccessDirection direction,
                                    ReleaseSafetyMode releaseSafetyMode) {
        return new AccessPoint(id, facilityId, spaceId, name, type, direction,
            releaseSafetyMode, AccessPointStatus.DRAFT);
    }

    public static AccessPoint draft(FacilityId facilityId, SpaceId spaceId,
                                    String name, AccessPointType type, AccessDirection direction,
                                    ReleaseSafetyMode releaseSafetyMode) {
        return draft(AccessPointId.generate(), facilityId, spaceId, name, type, direction,
            releaseSafetyMode);
    }

    public AccessPointId id() { return id; }
    public FacilityId facilityId() { return facilityId; }
    public SpaceId spaceId() { return spaceId; }
    public String name() { return name; }
    public AccessPointType type() { return type; }
    public AccessDirection direction() { return direction; }
    public ReleaseSafetyMode releaseSafetyMode() { return releaseSafetyMode; }
    public AccessPointStatus status() { return status; }

    public AccessPoint activate() {
        if (status != AccessPointStatus.DRAFT && status != AccessPointStatus.SUSPENDED) {
            throw new IllegalStateException("Only draft or suspended access points can be activated");
        }
        return copy(AccessPointStatus.ACTIVE);
    }

    public AccessPoint suspend() {
        if (status != AccessPointStatus.ACTIVE) {
            throw new IllegalStateException("Only active access points can be suspended");
        }
        return copy(AccessPointStatus.SUSPENDED);
    }

    public AccessPoint retire() {
        if (status == AccessPointStatus.RETIRED) {
            throw new IllegalStateException("Access point is already retired");
        }
        return copy(AccessPointStatus.RETIRED);
    }

    private AccessPoint copy(AccessPointStatus nextStatus) {
        return new AccessPoint(id, facilityId, spaceId, name, type, direction,
            releaseSafetyMode, nextStatus);
    }

    private static String requireName(String value) {
        Objects.requireNonNull(value, "Access point name must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Access point name must not be blank");
        }
        return normalized;
    }
}
