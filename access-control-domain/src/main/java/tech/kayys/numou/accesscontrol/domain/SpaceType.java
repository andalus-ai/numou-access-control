package tech.kayys.numou.accesscontrol.domain;

/** Logical places within a facility; doors and readers are access points, not spaces. */
public enum SpaceType {
    BUILDING,
    FLOOR,
    ZONE,
    ROOM
}
