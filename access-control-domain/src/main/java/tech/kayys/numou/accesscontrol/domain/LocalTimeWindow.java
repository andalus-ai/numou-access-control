package tech.kayys.numou.accesscontrol.domain;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Half-open local-time interval. End before start means the interval crosses
 * midnight; equal endpoints are rejected to avoid ambiguous 24-hour windows.
 */
public record LocalTimeWindow(LocalTime startInclusive, LocalTime endExclusive) {
    public LocalTimeWindow {
        Objects.requireNonNull(startInclusive, "Window start must not be null");
        Objects.requireNonNull(endExclusive, "Window end must not be null");
        if (startInclusive.equals(endExclusive)) {
            throw new IllegalArgumentException("A time window cannot have equal start and end");
        }
    }

    public boolean crossesMidnight() {
        return endExclusive.isBefore(startInclusive);
    }

    public boolean contains(LocalTime time) {
        Objects.requireNonNull(time, "Time must not be null");
        if (crossesMidnight()) {
            return !time.isBefore(startInclusive) || time.isBefore(endExclusive);
        }
        return !time.isBefore(startInclusive) && time.isBefore(endExclusive);
    }

    public boolean containsAfterMidnight(LocalTime time) {
        return crossesMidnight() && time.isBefore(endExclusive);
    }
}
