package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant; import java.util.Objects;
/** One-time, tenant-bound proof-of-possession challenge. Only a digest and opaque nonce handle are persisted. */
public final class DeviceEnrollmentChallenge {
    private final TenantId tenantId; private final DeviceEnrollmentChallengeId id; private final AccessDeviceId deviceId;
    private final DeviceKeyReference keyReference; private final DeviceKeyFingerprint fingerprint;
    private final long generation; private final String operatorReference,nonceReference,nonceDigest;
    private final Instant issuedAt,expiresAt; private final DeviceEnrollmentChallengeStatus status;
    private DeviceEnrollmentChallenge(TenantId tenantId,DeviceEnrollmentChallengeId id,AccessDeviceId deviceId,
            DeviceKeyReference keyReference,DeviceKeyFingerprint fingerprint,long generation,String operatorReference,
            String nonceReference,String nonceDigest,Instant issuedAt,Instant expiresAt,DeviceEnrollmentChallengeStatus status){
        this.tenantId=Objects.requireNonNull(tenantId);this.id=Objects.requireNonNull(id);this.deviceId=Objects.requireNonNull(deviceId);
        this.keyReference=Objects.requireNonNull(keyReference);this.fingerprint=Objects.requireNonNull(fingerprint);
        if(generation<1)throw new IllegalArgumentException("Key generation must be positive");
        this.generation=generation;this.operatorReference=requireText(operatorReference,"Operator reference");
        this.nonceReference=requireText(nonceReference,"Nonce reference");this.nonceDigest=requireText(nonceDigest,"Nonce digest");
        if(!this.nonceDigest.matches("sha256:[0-9a-f]{64}"))throw new IllegalArgumentException("Nonce digest must be normalized SHA-256");
        this.issuedAt=Objects.requireNonNull(issuedAt);this.expiresAt=Objects.requireNonNull(expiresAt);
        if(!expiresAt.isAfter(issuedAt))throw new IllegalArgumentException("Expiry must be after issue time");
        this.status=Objects.requireNonNull(status);
    }
    public static DeviceEnrollmentChallenge issue(TenantId tenantId,DeviceEnrollmentChallengeId id,AccessDeviceId deviceId,
            DeviceKeyReference keyReference,DeviceKeyFingerprint fingerprint,long generation,String operatorReference,
            String nonceReference,String nonceDigest,Instant issuedAt,Instant expiresAt){
        return restore(tenantId,id,deviceId,keyReference,fingerprint,generation,operatorReference,nonceReference,
            nonceDigest,issuedAt,expiresAt,DeviceEnrollmentChallengeStatus.PENDING);
    }
    /** Rehydrates persisted lifecycle state; adapters must source every field from the tenant-scoped row. */
    public static DeviceEnrollmentChallenge restore(TenantId tenantId,DeviceEnrollmentChallengeId id,AccessDeviceId deviceId,
            DeviceKeyReference keyReference,DeviceKeyFingerprint fingerprint,long generation,String operatorReference,
            String nonceReference,String nonceDigest,Instant issuedAt,Instant expiresAt,DeviceEnrollmentChallengeStatus status){
        return new DeviceEnrollmentChallenge(tenantId,id,deviceId,keyReference,fingerprint,generation,operatorReference,
            nonceReference,nonceDigest,issuedAt,expiresAt,status);
    }
    public TenantId tenantId(){return tenantId;} public DeviceEnrollmentChallengeId id(){return id;}
    public AccessDeviceId deviceId(){return deviceId;} public DeviceKeyReference keyReference(){return keyReference;}
    public DeviceKeyFingerprint fingerprint(){return fingerprint;} public long generation(){return generation;}
    public String operatorReference(){return operatorReference;} public String nonceReference(){return nonceReference;}
    public String nonceDigest(){return nonceDigest;} public Instant issuedAt(){return issuedAt;}
    public Instant expiresAt(){return expiresAt;} public DeviceEnrollmentChallengeStatus status(){return status;}
    public boolean isPendingAt(Instant now){Objects.requireNonNull(now);return status==DeviceEnrollmentChallengeStatus.PENDING
        && !now.isBefore(issuedAt)&&now.isBefore(expiresAt);}
    private static String requireText(String value,String label){
        Objects.requireNonNull(value,label+" must not be null");String v=value.trim();
        if(v.isEmpty()||v.length()>512||v.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label+" must be non-blank bounded text");
        return v;
    }
}