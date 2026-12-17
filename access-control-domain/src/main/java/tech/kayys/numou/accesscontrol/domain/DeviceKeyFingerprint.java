package tech.kayys.numou.accesscontrol.domain;

import java.util.Locale;
import java.util.Objects;

/** Public SHA-256 fingerprint of a registered device public key or certificate. */
public record DeviceKeyFingerprint(String value) {
    public DeviceKeyFingerprint {
        Objects.requireNonNull(value, "Fingerprint must not be null");
        value = value.trim().toLowerCase(Locale.ROOT);
        if (!value.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Fingerprint must use sha256:<64 lowercase hex characters>");
        }
    }
}
