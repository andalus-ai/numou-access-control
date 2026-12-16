package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/**
 * Explicit association between one reader-capable device and an access point.
 * Facility/tenant membership and uniqueness must be checked by the application
 * transaction against authoritative repositories.
 */
public record ReaderAttachment(AccessPointId accessPointId, AccessDeviceId deviceId,
                               ReaderPosition position) {
    public ReaderAttachment {
        Objects.requireNonNull(accessPointId, "Access point id must not be null");
        Objects.requireNonNull(deviceId, "Device id must not be null");
        Objects.requireNonNull(position, "Reader position must not be null");
    }

    public static ReaderAttachment attach(AccessPoint accessPoint, AccessDevice device,
                                          ReaderPosition position) {
        Objects.requireNonNull(accessPoint, "Access point must not be null");
        Objects.requireNonNull(device, "Device must not be null");
        if (!device.supports(DeviceCapability.READER)) {
            throw new IllegalArgumentException("Only reader-capable devices can be attached as readers");
        }
        if (!accessPoint.facilityId().equals(device.facilityId())) {
            throw new IllegalArgumentException("Reader and access point must belong to the same facility");
        }
        if (accessPoint.status() == AccessPointStatus.RETIRED) {
            throw new IllegalStateException("Cannot attach a reader to a retired access point");
        }
        if (device.status() == AccessDeviceStatus.RETIRED) {
            throw new IllegalStateException("Cannot attach a retired device");
        }
        return new ReaderAttachment(accessPoint.id(), device.id(), position);
    }
}
