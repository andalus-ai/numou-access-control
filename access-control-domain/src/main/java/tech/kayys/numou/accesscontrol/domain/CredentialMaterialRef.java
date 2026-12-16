package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/**
 * Opaque reference to protected verifier material held by a credential provider.
 * It must never contain a card UID, PIN, biometric sample/template, key or token.
 */
public record CredentialMaterialRef(String value) {
    public CredentialMaterialRef {
        Objects.requireNonNull(value, "Credential material reference must not be null");
        value = value.trim();
        if (value.isEmpty()) throw new IllegalArgumentException("Credential material reference must not be blank");
        if (value.length() > 512) throw new IllegalArgumentException("Credential material reference is too long");
    }
}
