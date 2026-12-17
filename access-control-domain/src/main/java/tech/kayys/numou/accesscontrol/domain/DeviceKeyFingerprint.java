package tech.kayys.numou.accesscontrol.domain;

import java.util.Locale;
import java.util.Objects;

/** SHA-256 fingerprint of a public key; never the private key or shared secret. */
public record DeviceKeyFingerprint(String value) {
    public DeviceKeyFingerprint {
        Objects.requireNonNull(value, "Fingerprint must not be null");
        value = value.trim().toLowerCase(Locale.ROOT);
        if (!value.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Device key fingerprint must be a 32-byte SHA-256 hex digest");
        }
    }
}
