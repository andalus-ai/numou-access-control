package tech.kayys.numou.accesscontrol.transport.gateway;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Versioned, unambiguous length-prefixed encoding for gateway signature input. */
public final class GatewayAttestationCanonicalizer {
    private static final byte[] DOMAIN = "NUMOU-ACCESS-CONTROL-GATEWAY-ATTESTATION-V1".getBytes(StandardCharsets.US_ASCII);

    public byte[] canonicalBytes(GatewayDeviceAttestation a) {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(DOMAIN.length);
            out.write(DOMAIN);
            write(out, a.gatewayId());
            write(out, a.signingKeyId());
            write(out, a.audience());
            write(out, a.tenantId().value().toString());
            write(out, a.deviceId().value().toString());
            write(out, a.keyReference().value());
            write(out, a.fingerprint().value());
            out.writeLong(a.keyGeneration());
            write(out, a.gatewaySessionReference());
            write(out, a.originalDeviceConnectionReference());
            write(out, a.originalDeviceChannelBindingDigest());
            write(out, a.eventId().toString());
            write(out, a.eventType());
            write(out, a.payloadDigest());
            write(out, a.nonce());
            out.writeLong(a.issuedAt().getEpochSecond());
            out.writeInt(a.issuedAt().getNano());
            out.writeLong(a.expiresAt().getEpochSecond());
            out.writeInt(a.expiresAt().getNano());
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("In-memory canonical encoding failed", impossible);
        }
    }

    private static void write(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
