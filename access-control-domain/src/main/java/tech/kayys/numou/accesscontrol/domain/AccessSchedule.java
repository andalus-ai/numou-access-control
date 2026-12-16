package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.time.DayOfWeek;

/**
 * Immutable weekly local-time schedule with explicit whole-day closure
 * exceptions. Intervals are half-open and may cross midnight.
 */
public final class AccessSchedule {
    private final Map<DayOfWeek, List<LocalTimeWindow>> weeklyWindows;
    private final Set<LocalDate> closedDates;

    private AccessSchedule(Map<DayOfWeek, List<LocalTimeWindow>> weeklyWindows,
                           Set<LocalDate> closedDates) {
        Objects.requireNonNull(weeklyWindows, "Weekly windows must not be null");
        EnumMap<DayOfWeek, List<LocalTimeWindow>> copy = new EnumMap<>(DayOfWeek.class);
        weeklyWindows.forEach((day, windows) -> {
            Objects.requireNonNull(day, "Schedule day must not be null");
            List<LocalTimeWindow> dayWindows = List.copyOf(Objects.requireNonNull(windows, "Day windows must not be null"));
            if (dayWindows.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Schedule windows cannot contain null");
            }
            copy.put(day, dayWindows);
        });
        this.weeklyWindows = Collections.unmodifiableMap(copy);
        this.closedDates = Set.copyOf(Objects.requireNonNull(closedDates, "Closed dates must not be null"));
    }

    public static AccessSchedule of(Map<DayOfWeek, List<LocalTimeWindow>> weeklyWindows,
                                    Set<LocalDate> closedDates) {
        return new AccessSchedule(weeklyWindows, closedDates);
    }

    public static AccessSchedule always() {
        EnumMap<DayOfWeek, List<LocalTimeWindow>> allDays = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            allDays.put(day, List.of(new LocalTimeWindow(LocalTime.MIDNIGHT, LocalTime.of(23, 59, 59, 999_999_999))));
        }
        return new AccessSchedule(allDays, Set.of());
    }

    public Map<DayOfWeek, List<LocalTimeWindow>> weeklyWindows() { return weeklyWindows; }
    public Set<LocalDate> closedDates() { return closedDates; }

    /** Evaluate an instant in the configured facility zone, never the host default zone. */
    public boolean isAllowedAt(Instant instant, ZoneId facilityZone) {
        Objects.requireNonNull(instant, "Evaluation instant must not be null");
        Objects.requireNonNull(facilityZone, "Facility time zone must not be null");
        ZonedDateTime local = instant.atZone(facilityZone);
        LocalDate date = local.toLocalDate();
        LocalTime time = local.toLocalTime();

        if (closedDates.contains(date)) return false;

        if (weeklyWindows.getOrDefault(date.getDayOfWeek(), List.of()).stream()
                .anyMatch(window -> window.contains(time))) {
            return true;
        }

        LocalDate previousDate = date.minusDays(1);
        if (closedDates.contains(previousDate)) return false;
        return weeklyWindows.getOrDefault(previousDate.getDayOfWeek(), List.of()).stream()
            .anyMatch(window -> window.containsAfterMidnight(time));
    }
}
