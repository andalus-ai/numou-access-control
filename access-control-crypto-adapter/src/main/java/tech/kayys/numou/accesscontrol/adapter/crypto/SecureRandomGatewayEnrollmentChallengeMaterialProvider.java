package tech.kayys.numou.accesscontrol.adapter.crypto;

import java.security.MessageDigest;import java.security.SecureRandom;import java.time.Instant;import java.util.Arrays;import java.util.HexFormat;import java.util.Objects;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Issues 256-bit gateway enrollment nonces into a tenant-aware protected vault. */
public final class SecureRandomGatewayEnrollmentChallengeMaterialProvider implements GatewayEnrollmentChallengeMaterialProvider {
 private final SecureRandom random;private final GatewayEnrollmentNonceVault vault;
 public SecureRandomGatewayEnrollmentChallengeMaterialProvider(SecureRandom random,GatewayEnrollmentNonceVault vault){this.random=Objects.requireNonNull(random);this.vault=Objects.requireNonNull(vault);}
 @Override public GatewayEnrollmentChallengeMaterial issue(TenantId tenantId,Instant expiresAt){Objects.requireNonNull(tenantId);Objects.requireNonNull(expiresAt);byte[] nonce=new byte[32];random.nextBytes(nonce);byte[] vaultCopy=nonce.clone();
  try{String reference=vault.store(tenantId,vaultCopy,expiresAt);String digest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));return new GatewayEnrollmentChallengeMaterial(nonce,reference,digest);}
  catch(Exception e){throw new IllegalStateException("Unable to issue gateway enrollment nonce",e);}finally{Arrays.fill(nonce,(byte)0);Arrays.fill(vaultCopy,(byte)0);}}
}
