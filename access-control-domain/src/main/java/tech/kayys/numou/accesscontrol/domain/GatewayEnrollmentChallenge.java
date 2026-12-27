package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** One-time gateway key proof challenge. Contains public key material only, never private credentials. */
public final class GatewayEnrollmentChallenge {
    private final TenantId tenantId; private final UUID id; private final String gatewayId,keyId,operatorReference;
    private final long generation; private final String fingerprint,keyAlgorithm,nonceReference,nonceDigest;
    private final byte[] subjectPublicKeyInfo; private final Instant issuedAt,expiresAt;
    private final GatewayEnrollmentChallengeStatus status;
    private GatewayEnrollmentChallenge(TenantId tenantId,UUID id,String gatewayId,String keyId,long generation,
            String fingerprint,String keyAlgorithm,byte[] spki,String operatorReference,String nonceReference,
            String nonceDigest,Instant issuedAt,Instant expiresAt,GatewayEnrollmentChallengeStatus status) {
        this.tenantId=Objects.requireNonNull(tenantId);this.id=Objects.requireNonNull(id);
        this.gatewayId=text(gatewayId,"gateway id");this.keyId=text(keyId,"key id");
        if(generation<1)throw new IllegalArgumentException("Generation must be positive");this.generation=generation;
        this.fingerprint=text(fingerprint,"fingerprint");if(!fingerprint.matches("sha256:[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid SHA-256 fingerprint");
        this.keyAlgorithm=text(keyAlgorithm,"key algorithm");if(!java.util.Set.of("Ed25519","EC","RSA").contains(keyAlgorithm))throw new IllegalArgumentException("Unsupported key algorithm");
        Objects.requireNonNull(spki);if(spki.length<32||spki.length>8192)throw new IllegalArgumentException("Invalid SPKI size");this.subjectPublicKeyInfo=spki.clone();
        this.operatorReference=text(operatorReference,"operator reference");this.nonceReference=text(nonceReference,"nonce reference");
        this.nonceDigest=text(nonceDigest,"nonce digest");if(!nonceDigest.matches("sha256:[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid nonce digest");
        this.issuedAt=Objects.requireNonNull(issuedAt);this.expiresAt=Objects.requireNonNull(expiresAt);
        if(!expiresAt.isAfter(issuedAt))throw new IllegalArgumentException("Expiry must follow issue time");this.status=Objects.requireNonNull(status);
    }
    public static GatewayEnrollmentChallenge issue(TenantId tenant,UUID id,String gateway,String key,long generation,
            String fingerprint,String algorithm,byte[] spki,String operator,String nonceRef,String nonceDigest,Instant issued,Instant expires) {
        return new GatewayEnrollmentChallenge(tenant,id,gateway,key,generation,fingerprint,algorithm,spki,operator,nonceRef,nonceDigest,issued,expires,GatewayEnrollmentChallengeStatus.PENDING);
    }
    public static GatewayEnrollmentChallenge restore(TenantId tenant,UUID id,String gateway,String key,long generation,
            String fingerprint,String algorithm,byte[] spki,String operator,String nonceRef,String nonceDigest,Instant issued,Instant expires,GatewayEnrollmentChallengeStatus status) {
        return new GatewayEnrollmentChallenge(tenant,id,gateway,key,generation,fingerprint,algorithm,spki,operator,nonceRef,nonceDigest,issued,expires,status);
    }
    public boolean pendingAt(Instant now){return status==GatewayEnrollmentChallengeStatus.PENDING&&!now.isBefore(issuedAt)&&now.isBefore(expiresAt);}
    public TenantId tenantId(){return tenantId;} public UUID id(){return id;} public String gatewayId(){return gatewayId;}
    public String keyId(){return keyId;} public long generation(){return generation;} public String fingerprint(){return fingerprint;}
    public String keyAlgorithm(){return keyAlgorithm;} public byte[] subjectPublicKeyInfo(){return subjectPublicKeyInfo.clone();}
    public String operatorReference(){return operatorReference;} public String nonceReference(){return nonceReference;}
    public String nonceDigest(){return nonceDigest;} public Instant issuedAt(){return issuedAt;} public Instant expiresAt(){return expiresAt;}
    public GatewayEnrollmentChallengeStatus status(){return status;}
    private static String text(String v,String label){Objects.requireNonNull(v,label);String n=v.trim();if(n.isEmpty()||n.length()>512||n.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException(label+" must be bounded non-blank text");return n;}
}
