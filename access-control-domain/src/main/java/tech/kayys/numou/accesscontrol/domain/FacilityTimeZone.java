package tech.kayys.numou.accesscontrol.domain;

import java.time.ZoneId;
import java.util.Objects;

/** Explicit IANA time zone configuration for a physical facility. */
public record FacilityTimeZone(FacilityId facilityId, ZoneId zoneId) {
    public FacilityTimeZone {
        Objects.requireNonNull(facilityId, "Facility id must not be null");
        Objects.requireNonNull(zoneId, "Facility time zone must not be null");
    }

    public static FacilityTimeZone of(FacilityId facilityId, String ianaZoneId) {
        Objects.requireNonNull(ianaZoneId, "IANA time-zone id must not be null");
        String normalized = ianaZoneId.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("IANA time-zone id must not be blank");
        if (!ZoneId.getAvailableZoneIds().contains(normalized)) {
            throw new IllegalArgumentException("Time zone must be a recognized IANA zone id: " + normalized);
        }
        return new FacilityTimeZone(facilityId, ZoneId.of(normalized));
    }
}
