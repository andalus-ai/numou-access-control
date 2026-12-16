package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AccessScheduleTest {
    @Test void evaluatesWeeklyWindowsInFacilityZoneNotHostZone() {
        AccessSchedule schedule = AccessSchedule.of(
            Map.of(DayOfWeek.MONDAY, List.of(new LocalTimeWindow(LocalTime.of(9, 0), LocalTime.of(17, 0)))),
            Set.of());
        ZoneId jakarta = ZoneId.of("Asia/Jakarta");
        assertTrue(schedule.isAllowedAt(Instant.parse("2026-06-01T03:00:00Z"), jakarta));
        assertFalse(schedule.isAllowedAt(Instant.parse("2026-06-01T10:00:00Z"), jakarta));
    }

    @Test void supportsOvernightWindowsAndHalfOpenEnd() {
        AccessSchedule schedule = AccessSchedule.of(
            Map.of(DayOfWeek.FRIDAY, List.of(new LocalTimeWindow(LocalTime.of(22, 0), LocalTime.of(2, 0)))),
            Set.of());
        ZoneId jakarta = ZoneId.of("Asia/Jakarta");
        assertTrue(schedule.isAllowedAt(Instant.parse("2026-06-05T16:00:00Z"), jakarta));
        assertTrue(schedule.isAllowedAt(Instant.parse("2026-06-05T18:00:00Z"), jakarta));
        assertFalse(schedule.isAllowedAt(Instant.parse("2026-06-05T19:00:00Z"), jakarta));
    }

    @Test void overnightWindowDoesNotLeakIntoMorningWithoutPreviousDayRule() {\n        AccessSchedule schedule = AccessSchedule.of(\n            Map.of(DayOfWeek.TUESDAY, List.of(new LocalTimeWindow(LocalTime.of(22, 0), LocalTime.of(2, 0)))),\n            Set.of());\n        assertFalse(schedule.isAllowedAt(Instant.parse("2026-06-01T18:00:00Z"), ZoneId.of("Asia/Jakarta")));\n    }\n\n    @Test void closedDateOverridesWeeklyAndOvernightWindows() {
        LocalDate holiday = LocalDate.of(2026, 6, 8);
        AccessSchedule schedule = AccessSchedule.of(
            Map.of(DayOfWeek.SUNDAY, List.of(new LocalTimeWindow(LocalTime.of(22, 0), LocalTime.of(2, 0))),
                   DayOfWeek.MONDAY, List.of(new LocalTimeWindow(LocalTime.of(9, 0), LocalTime.of(17, 0)))),
            Set.of(holiday));
        ZoneId jakarta = ZoneId.of("Asia/Jakarta");
        assertFalse(schedule.isAllowedAt(Instant.parse("2026-06-07T18:00:00Z"), jakarta));
        assertFalse(schedule.isAllowedAt(Instant.parse("2026-06-08T04:00:00Z"), jakarta));
    }

    @Test void handlesDaylightSavingGapAndOverlapByMappingEachInstantToLocalTime() {
        AccessSchedule gapSchedule = AccessSchedule.of(
            Map.of(DayOfWeek.SUNDAY, List.of(new LocalTimeWindow(LocalTime.of(2, 30), LocalTime.of(3, 30)))),
            Set.of());
        ZoneId newYork = ZoneId.of("America/New_York");
        assertTrue(gapSchedule.isAllowedAt(Instant.parse("2026-03-08T07:15:00Z"), newYork));

        AccessSchedule overlapSchedule = AccessSchedule.of(
            Map.of(DayOfWeek.SUNDAY, List.of(new LocalTimeWindow(LocalTime.of(1, 0), LocalTime.of(1, 30)))),
            Set.of());
        assertTrue(overlapSchedule.isAllowedAt(Instant.parse("2026-11-01T05:15:00Z"), newYork));
        assertTrue(overlapSchedule.isAllowedAt(Instant.parse("2026-11-01T06:15:00Z"), newYork));
    }

    @Test void rejectsInvalidZonesAndEqualWindowEndpoints() {
        assertThrows(DateTimeException.class, () -> FacilityTimeZone.of(FacilityId.generate(), "Not/A_Zone"));
        assertThrows(IllegalArgumentException.class, () -> FacilityTimeZone.of(FacilityId.generate(), "+07:00"));
        assertThrows(IllegalArgumentException.class,
            () -> new LocalTimeWindow(LocalTime.NOON, LocalTime.NOON));
    }

    @Test void scheduledPolicyRequiresMatchingFacilityZoneAndDeniesOutsideWindow() {
        TenantId tenant = TenantId.generate();
        AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());
        Instant now = Instant.parse("2026-06-01T02:00:00Z");
        Facility facility = Facility.draft(tenant, "HQ")
            .registerSpace(new Space(SpaceId.generate(), "Building", SpaceType.BUILDING, null)).activate();
        AccessPoint point = AccessPoint.draft(facility.id(), facility.spaces().keySet().iterator().next(),
            "Main door", AccessPointType.DOOR, AccessDirection.BIDIRECTIONAL,
            ReleaseSafetyMode.SITE_ENGINEERED).activate();
        Credential credential = Credential.provisioned(tenant, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://opaque"), now.minusSeconds(60), now.plusSeconds(86400)).activate(now);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, credential,
            AccessScope.accessPoint(point), now.minusSeconds(30), now.plusSeconds(86400)).activate(credential, now);
        AccessSchedule schedule = AccessSchedule.of(
            Map.of(DayOfWeek.MONDAY, List.of(new LocalTimeWindow(LocalTime.of(8, 0), LocalTime.of(10, 0)))),
            Set.of());
        AccessPolicy policy = AccessPolicy.activeScheduled(tenant, point.id(), 4, now.minusSeconds(10),
            now.plusSeconds(86400), Set.of(CredentialType.PHYSICAL_CARD), Set.of(AccessDirection.ENTRY),
            Set.of(subject), schedule);
        AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();

        AccessEvaluationInput noZone = new AccessEvaluationInput(tenant, now, assignment, credential,
            point, AccessDirection.ENTRY, true, true);
        assertEquals(AccessDecisionOutcome.INDETERMINATE, evaluator.evaluate(policy, noZone).outcome());

        AccessEvaluationInput correctZone = new AccessEvaluationInput(tenant, now, assignment, credential,
            point, AccessDirection.ENTRY, true, true, FacilityTimeZone.of(facility.id(), "Asia/Jakarta"));
        assertEquals(AccessDecisionOutcome.GRANTED, evaluator.evaluate(policy, correctZone).outcome());

        AccessEvaluationInput wrongZone = new AccessEvaluationInput(tenant, now, assignment, credential,
            point, AccessDirection.ENTRY, true, true, FacilityTimeZone.of(FacilityId.generate(), "Asia/Jakarta"));
        assertEquals(AccessDecisionOutcome.INDETERMINATE, evaluator.evaluate(policy, wrongZone).outcome());

        AccessEvaluationInput outside = new AccessEvaluationInput(tenant, Instant.parse("2026-06-01T12:00:00Z"),
            assignment, credential, point, AccessDirection.ENTRY, true, true,
            FacilityTimeZone.of(facility.id(), "Asia/Jakarta"));
        assertEquals(AccessDecisionReasonCode.OUTSIDE_SCHEDULE, evaluator.evaluate(policy, outside).reasonCode());
    }
}
