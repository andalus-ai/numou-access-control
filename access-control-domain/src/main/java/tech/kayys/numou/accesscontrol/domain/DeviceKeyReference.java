package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/** Opaque reference to key material held by an external KMS, HSM or certificate store. */
public record DeviceKeyReference(String value) {
    public DeviceKeyReference {
        Objects.requireNonNull(value, "Key reference must not be null");
        value = value.trim();
        if (value.isEmpty() || value.length() > 512 || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Key reference must be a non-blank opaque handle");
        }
    }
}
