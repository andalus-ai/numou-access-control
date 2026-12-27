package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;
import java.util.Set;

/**
 * Logical registration of a physical unit. Manufacturer protocols, connectivity,
 * secrets and observed telemetry belong to adapters and operational projections.
 */
public final class AccessDevice {
    private final AccessDeviceId id;
    private final FacilityId facilityId;
    private final String name;
    private final Set<DeviceCapability> capabilities;
    private final Set<CredentialPresentationMode> presentationModes;
    private final AccessDeviceStatus status;

    private AccessDevice(AccessDeviceId id, FacilityId facilityId, String name,
                         Set<DeviceCapability> capabilities,
                         Set<CredentialPresentationMode> presentationModes,
                         AccessDeviceStatus status) {
        this.id = Objects.requireNonNull(id, "Device id must not be null");
        this.facilityId = Objects.requireNonNull(facilityId, "Facility id must not be null");
        this.name = requireName(name);
        this.capabilities = Set.copyOf(Objects.requireNonNull(capabilities, "Capabilities must not be null"));
        this.presentationModes = Set.copyOf(Objects.requireNonNull(presentationModes,
            "Presentation modes must not be null"));
        if (this.capabilities.isEmpty()) {
            throw new IllegalArgumentException("A device must declare at least one capability");
        }
        if (!this.capabilities.contains(DeviceCapability.READER) && !this.presentationModes.isEmpty()) {
            throw new IllegalArgumentException("Only reader-capable devices may declare presentation modes");
        }
        if (this.capabilities.contains(DeviceCapability.READER) && this.presentationModes.isEmpty()) {
            throw new IllegalArgumentException("A reader must declare at least one presentation mode");
        }
        this.status = Objects.requireNonNull(status, "Device status must not be null");
    }

    public static AccessDevice draft(AccessDeviceId id, FacilityId facilityId, String name,
                                     Set<DeviceCapability> capabilities,
                                     Set<CredentialPresentationMode> presentationModes) {
        return new AccessDevice(id, facilityId, name, capabilities, presentationModes,
            AccessDeviceStatus.DRAFT);
    }

    /** Rehydrates an authoritative tenant-scoped registration from persistence. */
    public static AccessDevice restore(AccessDeviceId id, FacilityId facilityId, String name,
                                     Set<DeviceCapability> capabilities,
                                     Set<CredentialPresentationMode> presentationModes,
                                     AccessDeviceStatus status) {
        return new AccessDevice(id, facilityId, name, capabilities, presentationModes, status);
    }

    public static AccessDevice draft(FacilityId facilityId, String name,
                                     Set<DeviceCapability> capabilities,
                                     Set<CredentialPresentationMode> presentationModes) {
        return draft(AccessDeviceId.generate(), facilityId, name, capabilities, presentationModes);
    }

    public AccessDeviceId id() { return id; }
    public FacilityId facilityId() { return facilityId; }
    public String name() { return name; }
    public Set<DeviceCapability> capabilities() { return capabilities; }
    public Set<CredentialPresentationMode> presentationModes() { return presentationModes; }
    public AccessDeviceStatus status() { return status; }

    public boolean supports(DeviceCapability capability) {
        return capabilities.contains(Objects.requireNonNull(capability));
    }

    public AccessDevice activate() {
        if (status != AccessDeviceStatus.DRAFT && status != AccessDeviceStatus.SUSPENDED) {
            throw new IllegalStateException("Only draft or suspended devices can be activated");
        }
        return copy(AccessDeviceStatus.ACTIVE);
    }

    public AccessDevice suspend() {
        if (status != AccessDeviceStatus.ACTIVE) {
            throw new IllegalStateException("Only active devices can be suspended");
        }
        return copy(AccessDeviceStatus.SUSPENDED);
    }

    public AccessDevice retire() {
        if (status == AccessDeviceStatus.RETIRED) {
            throw new IllegalStateException("Device is already retired");
        }
        return copy(AccessDeviceStatus.RETIRED);
    }

    private AccessDevice copy(AccessDeviceStatus nextStatus) {
        return new AccessDevice(id, facilityId, name, capabilities, presentationModes, nextStatus);
    }

    private static String requireName(String value) {
        Objects.requireNonNull(value, "Device name must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("Device name must not be blank");
        return normalized;
    }
}
