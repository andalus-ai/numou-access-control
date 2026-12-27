package tech.kayys.numou.accesscontrol.application.port;
import java.util.Objects;
/** Raw nonce is returned once; adapters retain it behind an opaque, short-lived reference and persist only its digest. */
public final class EnrollmentChallengeMaterial {
    private final byte[] nonce;
    private final String nonceReference;
    private final String nonceDigest;
    public EnrollmentChallengeMaterial(byte[] nonce, String nonceReference, String nonceDigest) {
        Objects.requireNonNull(nonce, "Nonce must not be null");
        if (nonce.length < 32) throw new IllegalArgumentException("Nonce must contain at least 256 bits");
        this.nonce = nonce.clone();
        this.nonceReference = requireText(nonceReference, "Nonce reference");
        this.nonceDigest = Objects.requireNonNull(nonceDigest, "Nonce digest must not be null");
        if (!nonceDigest.matches("sha256:[0-9a-f]{64}"))
            throw new IllegalArgumentException("Nonce digest must be normalized SHA-256");
    }
    public byte[] nonce() { return nonce.clone(); }
    public String nonceReference() { return nonceReference; }
    public String nonceDigest() { return nonceDigest; }
    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 512 || normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must be non-blank bounded text");
        return normalized;
    }
}