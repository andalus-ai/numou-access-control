package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tenant-owned facility aggregate. It manages logical space topology only;
 * physical doors, readers and controllers are modeled as access points/devices.
 */
public final class Facility {
    private final FacilityId id;
    private final TenantId tenantId;
    private final String name;
    private final FacilityStatus status;
    private final Map<SpaceId, Space> spaces;

    private Facility(FacilityId id, TenantId tenantId, String name,
                     FacilityStatus status, Map<SpaceId, Space> spaces) {
        this.id = Objects.requireNonNull(id, "Facility id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant id must not be null");
        this.name = requireName(name);
        this.status = Objects.requireNonNull(status, "Facility status must not be null");
        this.spaces = Collections.unmodifiableMap(new HashMap<>(spaces));
    }

    public static Facility draft(FacilityId id, TenantId tenantId, String name) {
        return new Facility(id, tenantId, name, FacilityStatus.DRAFT, Map.of());
    }

    public static Facility draft(TenantId tenantId, String name) {
        return draft(FacilityId.generate(), tenantId, name);
    }

    public FacilityId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public String name() { return name; }
    public FacilityStatus status() { return status; }
    public Map<SpaceId, Space> spaces() { return spaces; }

    public Space requireSpace(SpaceId spaceId) {
        Objects.requireNonNull(spaceId, "Space id must not be null");
        Space result = spaces.get(spaceId);
        if (result == null) {
            throw new IllegalArgumentException("Space does not belong to this facility: " + spaceId);
        }
        return result;
    }

    public Facility registerSpace(Space space) {
        requireEditable();
        Objects.requireNonNull(space, "Space must not be null");
        if (spaces.containsKey(space.id())) {
            throw new IllegalArgumentException("Space already exists: " + space.id());
        }
        validateParent(space, spaces);
        Map<SpaceId, Space> next = new HashMap<>(spaces);
        next.put(space.id(), space);
        return copy(status, next);
    }

    public Facility moveSpace(SpaceId spaceId, SpaceId newParentId) {
        requireEditable();
        Space current = requireSpace(spaceId);
        if (current.type() == SpaceType.BUILDING) {
            throw new IllegalArgumentException("A building cannot be moved under another space");
        }
        Space parent = requireSpace(newParentId);
        validateParentType(current.type(), parent.type());
        if (spaceId.equals(newParentId) || isDescendant(newParentId, spaceId)) {
            throw new IllegalArgumentException("Moving this space would create a hierarchy cycle");
        }
        Map<SpaceId, Space> next = new HashMap<>(spaces);
        next.put(spaceId, current.withParent(newParentId));
        return copy(status, next);
    }

    public Facility activate() {
        if (status != FacilityStatus.DRAFT && status != FacilityStatus.SUSPENDED) {
            throw new IllegalStateException("Only draft or suspended facilities can be activated");
        }
        if (spaces.values().stream().noneMatch(space -> space.type() == SpaceType.BUILDING)) {
            throw new IllegalStateException("A facility needs at least one building before activation");
        }
        return copy(FacilityStatus.ACTIVE, spaces);
    }

    public Facility suspend() {
        if (status != FacilityStatus.ACTIVE) {
            throw new IllegalStateException("Only active facilities can be suspended");
        }
        return copy(FacilityStatus.SUSPENDED, spaces);
    }

    public Facility archive() {
        if (status == FacilityStatus.ARCHIVED) {
            throw new IllegalStateException("Facility is already archived");
        }
        return copy(FacilityStatus.ARCHIVED, spaces);
    }

    private boolean isDescendant(SpaceId candidate, SpaceId ancestor) {
        Space cursor = spaces.get(candidate);
        while (cursor != null && cursor.parentId() != null) {
            if (cursor.parentId().equals(ancestor)) {
                return true;
            }
            cursor = spaces.get(cursor.parentId());
        }
        return false;
    }

    private static void validateParent(Space space, Map<SpaceId, Space> existing) {
        if (space.type() == SpaceType.BUILDING) {
            return;
        }
        Space parent = existing.get(space.parentId());
        if (parent == null) {
            throw new IllegalArgumentException("Parent space must exist in the same facility");
        }
        validateParentType(space.type(), parent.type());
    }

    private static void validateParentType(SpaceType child, SpaceType parent) {
        boolean valid = switch (child) {
            case BUILDING -> false;
            case FLOOR -> parent == SpaceType.BUILDING;
            case ZONE -> parent == SpaceType.BUILDING || parent == SpaceType.FLOOR || parent == SpaceType.ZONE;
            case ROOM -> parent == SpaceType.FLOOR || parent == SpaceType.ZONE;
        };
        if (!valid) {
            throw new IllegalArgumentException("Invalid parent type " + parent + " for " + child);
        }
    }

    private void requireEditable() {
        if (status == FacilityStatus.ARCHIVED) {
            throw new IllegalStateException("Archived facilities cannot be modified");
        }
    }

    private Facility copy(FacilityStatus nextStatus, Map<SpaceId, Space> nextSpaces) {
        return new Facility(id, tenantId, name, nextStatus, nextSpaces);
    }

    private static String requireName(String value) {
        Objects.requireNonNull(value, "Facility name must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Facility name must not be blank");
        }
        return normalized;
    }
}
