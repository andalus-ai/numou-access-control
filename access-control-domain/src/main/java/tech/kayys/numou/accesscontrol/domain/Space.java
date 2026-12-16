package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/** Immutable logical location in a facility hierarchy. */
public record Space(SpaceId id, String name, SpaceType type, SpaceId parentId) {
    public Space {
        Objects.requireNonNull(id, "Space id must not be null");
        Objects.requireNonNull(type, "Space type must not be null");
        name = requireName(name);
        if (type == SpaceType.BUILDING && parentId != null) {
            throw new IllegalArgumentException("A building must be a root space");
        }
        if (type != SpaceType.BUILDING && parentId == null) {
            throw new IllegalArgumentException(type + " must have a parent space");
        }
    }

    public Space withParent(SpaceId newParentId) {
        return new Space(id, name, type, newParentId);
    }

    private static String requireName(String value) {
        Objects.requireNonNull(value, "Space name must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Space name must not be blank");
        }
        return normalized;
    }
}
