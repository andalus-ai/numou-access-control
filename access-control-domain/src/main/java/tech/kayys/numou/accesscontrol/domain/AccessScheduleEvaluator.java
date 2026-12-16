package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;

/** Validates facility/zone association before applying local schedule semantics. */
public final class AccessScheduleEvaluator {
    public AccessScheduleDecision evaluate(AccessSchedule schedule, FacilityId expectedFacilityId,
                                           FacilityTimeZone facilityTimeZone, Instant instant) {
        Objects.requireNonNull(schedule, "Schedule must not be null");
        Objects.requireNonNull(expectedFacilityId, "Expected facility id must not be null");
        Objects.requireNonNull(instant, "Evaluation instant must not be null");
        if (facilityTimeZone == null) {
            return new AccessScheduleDecision(false, AccessScheduleReason.MISSING_TIME_ZONE);
        }
        if (!expectedFacilityId.equals(facilityTimeZone.facilityId())) {
            return new AccessScheduleDecision(false, AccessScheduleReason.FACILITY_MISMATCH);
        }
        boolean allowed = schedule.isAllowedAt(instant, facilityTimeZone.zoneId());
        return new AccessScheduleDecision(allowed, allowed
            ? AccessScheduleReason.ALLOWED : AccessScheduleReason.OUTSIDE_WINDOW);
    }
}
