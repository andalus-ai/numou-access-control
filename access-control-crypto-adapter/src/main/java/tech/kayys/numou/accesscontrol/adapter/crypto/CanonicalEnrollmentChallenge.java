package tech.kayys.numou.accesscontrol.adapter.crypto;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge;
/** Stable, versioned, domain-separated signing representation for enrollment proof v1. */
public final class CanonicalEnrollmentChallenge {
    private static final byte[] DOMAIN = "NUMOU-PHYSICAL-ACCESS-ENROLLMENT-PROOF".getBytes(StandardCharsets.US_ASCII);
    private CanonicalEnrollmentChallenge() {}
    public static byte[] encode(DeviceEnrollmentChallenge c, byte[] nonce) {
        Objects.requireNonNull(c); Objects.requireNonNull(nonce);
        if (nonce.length < 32) throw new IllegalArgumentException("Nonce must contain at least 256 bits");
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writeBytes(out, DOMAIN); out.writeInt(1);
            writeText(out, c.tenantId().toString()); writeText(out, c.id().toString());
            writeText(out, c.deviceId().toString()); writeText(out, c.keyReference().toString());
            writeText(out, c.fingerprint().toString()); out.writeLong(c.generation());
            writeText(out, c.operatorReference()); out.writeLong(c.issuedAt().toEpochMilli());
            out.writeLong(c.expiresAt().toEpochMilli()); writeBytes(out, nonce); out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException("In-memory encoding failed", impossible); }
    }
    private static void writeText(DataOutputStream out, String s) throws IOException { writeBytes(out, Objects.requireNonNull(s).getBytes(StandardCharsets.UTF_8)); }
    private static void writeBytes(DataOutputStream out, byte[] b) throws IOException { out.writeInt(b.length); out.write(b); }
}
