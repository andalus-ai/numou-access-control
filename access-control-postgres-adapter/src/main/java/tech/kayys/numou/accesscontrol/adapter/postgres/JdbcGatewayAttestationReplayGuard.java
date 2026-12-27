package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.security.MessageDigest;import java.sql.*;import java.time.Instant;import java.time.Clock;import java.util.HexFormat;import java.util.Objects;import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard;import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Durable, tenant-scoped atomic replay claim. Raw gateway nonces are never persisted. */
public final class JdbcGatewayAttestationReplayGuard implements GatewayAttestationReplayGuard {
 private final JdbcAccessControlUnitOfWork uow;private final DeviceEnrollmentTransaction transaction;private final java.time.Duration retention;private final Clock clock;
 public JdbcGatewayAttestationReplayGuard(JdbcAccessControlUnitOfWork uow,DeviceEnrollmentTransaction transaction,java.time.Duration retention,Clock clock){this.uow=Objects.requireNonNull(uow);this.transaction=Objects.requireNonNull(transaction);this.retention=Objects.requireNonNull(retention);this.clock=Objects.requireNonNull(clock);if(retention.compareTo(java.time.Duration.ofMinutes(3))<0)throw new IllegalArgumentException("Replay retention must cover the two-minute maximum attestation lifetime and clock skew");}
 @Override public ClaimResult claim(TenantId tenant,String gateway,String nonce,UUID event,String assertion,Instant expires){Objects.requireNonNull(tenant);require(gateway);require(nonce);Objects.requireNonNull(event);digestFormat(assertion);Objects.requireNonNull(expires);if(!expires.isAfter(clock.instant()))throw new IllegalArgumentException("Cannot claim an expired gateway attestation");
  return transaction.execute(tenant,()->{var c=uow.currentConnection(tenant);String nonceDigest=sha256(nonce.getBytes(java.nio.charset.StandardCharsets.UTF_8));Instant retainUntil=expires.plus(retention);
   try(var insert=c.prepareStatement("""
    INSERT INTO access_control_gateway_attestation_nonce(tenant_id,gateway_id,nonce_digest,event_id,assertion_digest,expires_at,retain_until)
    VALUES(?,?,?,?,?,?,?) ON CONFLICT(tenant_id,gateway_id,nonce_digest) DO NOTHING
    """)){insert.setObject(1,tenant.value());insert.setString(2,gateway);insert.setString(3,nonceDigest);insert.setObject(4,event);insert.setString(5,assertion);insert.setTimestamp(6,Timestamp.from(expires));insert.setTimestamp(7,Timestamp.from(retainUntil));if(insert.executeUpdate()==1)return ClaimResult.NEW;} catch(SQLException e){throw new IllegalStateException("Failed to persist gateway replay claim",e);}
   try(var read=c.prepareStatement("SELECT event_id,assertion_digest FROM access_control_gateway_attestation_nonce WHERE tenant_id=? AND gateway_id=? AND nonce_digest=? FOR UPDATE")){read.setObject(1,tenant.value());read.setString(2,gateway);read.setString(3,nonceDigest);try(var rows=read.executeQuery()){if(!rows.next())throw new IllegalStateException("Replay claim disappeared after conflict");return event.equals(rows.getObject("event_id",UUID.class))&&MessageDigest.isEqual(assertion.getBytes(java.nio.charset.StandardCharsets.US_ASCII),rows.getString("assertion_digest").getBytes(java.nio.charset.StandardCharsets.US_ASCII))?ClaimResult.SAME_ASSERTION:ClaimResult.REPLAY;}}
   catch(SQLException e){throw new IllegalStateException("Failed to resolve gateway replay claim",e);}
  });
 }
 private static String sha256(byte[] b){try{return "sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}catch(Exception e){throw new IllegalStateException(e);}}
 private static void digestFormat(String v){if(v==null||!v.matches("sha256:[0-9a-f]{64}"))throw new IllegalArgumentException("Assertion digest must be normalized SHA-256");}
 private static void require(String v){if(v==null||v.isBlank()||v.length()>512||v.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Replay key must be bounded non-blank text");}
}
