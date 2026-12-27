package tech.kayys.numou.accesscontrol.transport.gateway;

import java.util.Objects;

/** Assertion and signature retrieved from a trusted server-side ingress context. */
public record GatewayAttestationEvidence(GatewayDeviceAttestation attestation, byte[] signature) {
    public GatewayAttestationEvidence {
        Objects.requireNonNull(attestation);
        Objects.requireNonNull(signature);
        if (signature.length < 32 || signature.length > 1024)
            throw new IllegalArgumentException("Gateway assertion signature has invalid length");
        signature = signature.clone();
    }
    @Override public byte[] signature() { return signature.clone(); }
}
