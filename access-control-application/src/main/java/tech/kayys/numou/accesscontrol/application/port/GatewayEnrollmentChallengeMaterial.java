package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;

/** One-time nonce response material. Call destroy after copying the nonce into the enrollment response. */
public final class GatewayEnrollmentChallengeMaterial {
    private final byte[] nonce;
    private final String nonceReference;
    private final String nonceDigest;

    public GatewayEnrollmentChallengeMaterial(byte[] nonce, String reference, String digest) {
        Objects.requireNonNull(nonce, "Nonce must not be null");
        if (nonce.length < 32) throw new IllegalArgumentException("Nonce must contain at least 256 bits");
        this.nonce = nonce.clone();
        this.nonceReference = requireText(reference, "Nonce reference");
        this.nonceDigest = requireText(digest, "Nonce digest");
        if (!nonceDigest.matches("sha256:[0-9a-f]{64}"))
            throw new IllegalArgumentException("Nonce digest must be normalized SHA-256");
    }

    public byte[] nonce() { return nonce.clone(); }
    public String nonceReference() { return nonceReference; }
    public String nonceDigest() { return nonceDigest; }
    public void destroy() { java.util.Arrays.fill(nonce, (byte) 0); }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 512
                || normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must be bounded non-blank text");
        return normalized;
    }
}
