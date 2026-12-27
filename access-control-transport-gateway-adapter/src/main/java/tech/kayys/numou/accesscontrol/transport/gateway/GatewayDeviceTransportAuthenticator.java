package tech.kayys.numou.accesscontrol.transport.gateway;

import java.security.MessageDigest;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.AuthenticatedDevicePeer;
import tech.kayys.numou.accesscontrol.application.port.EventBoundDeviceTransportAuthenticator;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeySessionIdentity;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState;
import tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/** Verifies event-bound gateway assertions and the authenticated live gateway connection. */
public final class GatewayDeviceTransportAuthenticator implements EventBoundDeviceTransportAuthenticator {
    private final LiveGatewayPeerResolver peers;
    private final LiveGatewayAttestationResolver assertions;
    private final GatewaySigningKeyResolver signingKeys;
    private final GatewayAttestationReplayGuard replayGuard;
    private final GatewayAttestationCanonicalizer canonicalizer;
    private final String audience, signatureAlgorithm;
    private final Duration maximumAssertionLifetime, allowedClockSkew;
    private final Clock clock;

    public GatewayDeviceTransportAuthenticator(LiveGatewayPeerResolver peers, LiveGatewayAttestationResolver assertions,
            GatewaySigningKeyResolver signingKeys, GatewayAttestationReplayGuard replayGuard,
            GatewayAttestationCanonicalizer canonicalizer, String audience, String signatureAlgorithm,
            Duration maximumAssertionLifetime, Duration allowedClockSkew, Clock clock) {
        this.peers=Objects.requireNonNull(peers); this.assertions=Objects.requireNonNull(assertions);
        this.signingKeys=Objects.requireNonNull(signingKeys); this.replayGuard=Objects.requireNonNull(replayGuard);
        this.canonicalizer=Objects.requireNonNull(canonicalizer); this.audience=require(audience);
        this.signatureAlgorithm=require(signatureAlgorithm);
        if(!java.util.Set.of("Ed25519","SHA256withECDSA","SHA384withECDSA","SHA256withRSA","SHA384withRSA").contains(this.signatureAlgorithm))
            throw new IllegalArgumentException("Unsupported gateway signature algorithm");
        this.maximumAssertionLifetime=positive(maximumAssertionLifetime);
        if(this.maximumAssertionLifetime.compareTo(Duration.ofMinutes(2))>0) throw new IllegalArgumentException("Assertion lifetime exceeds two minutes");
        this.allowedClockSkew=Objects.requireNonNull(allowedClockSkew);
        if(allowedClockSkew.isNegative()||allowedClockSkew.compareTo(Duration.ofSeconds(30))>0)
            throw new IllegalArgumentException("Clock skew must be between zero and thirty seconds");
        this.clock=Objects.requireNonNull(clock);
    }
    @Override public Optional<AuthenticatedDevicePeer> authenticate(TransportConnectionContext connection) {
        Objects.requireNonNull(connection); if(!connection.hasEventBinding()) return Optional.empty();
        var now=clock.instant(); AuthenticatedGatewayPeer peer=peers.resolve(connection).orElse(null);
        GatewayAttestationEvidence evidence=assertions.resolve(connection).orElse(null);
        if(peer==null||evidence==null||!peer.channelBindingReference().equals(connection.channelBindingReference())
                ||!peer.expiresAt().isAfter(now)||peer.authenticatedAt().isAfter(now)) return Optional.empty();
        GatewayDeviceAttestation a=evidence.attestation();
        if(!peer.tenantId().equals(a.tenantId())||!peer.gatewayId().equals(a.gatewayId())||!peer.gatewaySessionReference().equals(a.gatewaySessionReference())||!audience.equals(a.audience())
                ||!connection.eventId().equals(a.eventId())||!connection.eventType().equals(a.eventType())
                ||!connection.payloadDigest().equals(a.payloadDigest())||a.issuedAt().isAfter(now.plus(allowedClockSkew))
                ||!a.expiresAt().isAfter(now)||a.expiresAt().isAfter(a.issuedAt().plus(maximumAssertionLifetime))
                ||a.expiresAt().isAfter(peer.expiresAt())) return Optional.empty();
        GatewayKeyTrustState trust=signingKeys.resolve(a.tenantId(),a.gatewayId(),a.signingKeyId()).orElse(null);
        if(trust==null||!trust.tenantId().equals(a.tenantId())||!trust.gatewayId().equals(a.gatewayId())
                ||!trust.keyId().equals(a.signingKeyId())||!trust.trustedAt(now)
                ||!verify(trust.publicKey(),canonicalizer.canonicalBytes(a),evidence.signature())) return Optional.empty();
        String digest=digest(canonicalizer.canonicalBytes(a),evidence.signature());
        var claim=replayGuard.claim(a.tenantId(),a.gatewayId(),a.nonce(),a.eventId(),digest,a.expiresAt());
        if(claim==null||claim==GatewayAttestationReplayGuard.ClaimResult.REPLAY) return Optional.empty();
        var expiry=a.expiresAt().isBefore(peer.expiresAt())?a.expiresAt():peer.expiresAt();
        var authenticatedAt=a.issuedAt().isAfter(now)?now:a.issuedAt();
        return Optional.of(new AuthenticatedDevicePeer(a.tenantId(),a.deviceId(),a.keyReference(),a.fingerprint(),
                a.keyGeneration(),"gateway:"+digest,peer.channelBindingReference(),authenticatedAt,expiry,
                new GatewayKeySessionIdentity(a.gatewayId(),a.signingKeyId(),trust.generation())));
    }
    private boolean verify(java.security.PublicKey key,byte[] message,byte[] signatureBytes){
        try {
            if (key instanceof java.security.interfaces.RSAKey rsa && rsa.getModulus().bitLength() < 2048) return false;
            if (key instanceof java.security.interfaces.ECPublicKey ec
                    && ec.getParams().getCurve().getField().getFieldSize() < 256) return false;
            Signature s=Signature.getInstance(signatureAlgorithm);s.initVerify(key);s.update(message);return s.verify(signatureBytes);
        } catch(Exception invalid) { return false; }
    }
    private static String digest(byte[] message,byte[] signature){
        try{MessageDigest md=MessageDigest.getInstance("SHA-256");md.update(message);md.update(signature);return "sha256:"+HexFormat.of().formatHex(md.digest());}
        catch(Exception impossible){throw new IllegalStateException("SHA-256 unavailable",impossible);}
    }
    private static Duration positive(Duration v){Objects.requireNonNull(v);if(v.isZero()||v.isNegative())throw new IllegalArgumentException("Lifetime must be positive");return v;}
    private static String require(String v){Objects.requireNonNull(v);String n=v.trim();if(n.isEmpty()||n.length()>256)throw new IllegalArgumentException("Configuration value must be bounded");return n;}
}
