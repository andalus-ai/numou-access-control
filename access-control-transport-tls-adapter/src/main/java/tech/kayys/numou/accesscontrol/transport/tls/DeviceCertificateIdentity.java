package tech.kayys.numou.accesscontrol.transport.tls;

import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Certificate-to-registration mapping; trust is still rechecked by the application use case. */
public record DeviceCertificateIdentity(
        TenantId tenantId,
        AccessDeviceId deviceId,
        DeviceKeyReference keyReference,
        DeviceKeyFingerprint fingerprint,
        long keyGeneration) {
    public DeviceCertificateIdentity {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(deviceId);
        Objects.requireNonNull(keyReference);
        Objects.requireNonNull(fingerprint);
        if (keyGeneration < 1) throw new IllegalArgumentException("Key generation must be positive");
    }
}
