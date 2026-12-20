package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.AccessDevice;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;

/** Authoritative, tenant-scoped registration and key-generation snapshot. */
public record DeviceSessionTrustState(AccessDevice device, DeviceTrustBinding binding) {
    public DeviceSessionTrustState {
        Objects.requireNonNull(device); Objects.requireNonNull(binding);
        if (!device.id().equals(binding.deviceId()))
            throw new IllegalArgumentException("Device and trust binding identities differ");
    }
}
