package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.security.KeyFactory;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyRegistry;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** PostgreSQL gateway registry; all operations require the caller's tenant-bound JDBC unit of work. */
public final class JdbcGatewayKeyRegistry implements GatewayKeyRegistry {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    public JdbcGatewayKeyRegistry(JdbcAccessControlUnitOfWork unitOfWork) {
        this.unitOfWork=java.util.Objects.requireNonNull(unitOfWork);
    }
    @Override public Optional<GatewayKeyTrustState> find(TenantId tenantId,String gatewayId,String keyId) {
        return load(tenantId,gatewayId,keyId,null,false);
    }
    @Override public Optional<GatewayKeyTrustState> findForEvent(TenantId tenantId,String gatewayId,String keyId,long generation) {
        if(generation<1) throw new IllegalArgumentException("Generation must be positive");
        return load(tenantId,gatewayId,keyId,generation,true);
    }
    private Optional<GatewayKeyTrustState> load(TenantId tenantId,String gatewayId,String keyId,Long generation,boolean lock) {
        var connection=unitOfWork.currentConnection(tenantId);
        String sql="""
            SELECT k.gateway_id,k.key_id,k.generation,k.fingerprint,k.key_algorithm,k.public_key_spki,
                   k.status,k.valid_from,k.expires_at
              FROM access_control_gateway g
              JOIN access_control_gateway_signing_key k USING (tenant_id,gateway_id)
             WHERE g.tenant_id=? AND g.gateway_id=? AND g.status='ACTIVE' AND k.key_id=?
            """+(generation==null?"":" AND k.generation=?")+(lock?" FOR SHARE OF g,k":"");
        try(var s=connection.prepareStatement(sql)) {
            s.setObject(1,tenantId.value());s.setString(2,gatewayId);s.setString(3,keyId);
            if(generation!=null)s.setLong(4,generation);
            try(var rows=s.executeQuery()) {
                if(!rows.next())return Optional.empty();
                String algorithm=rows.getString("key_algorithm");
                PublicKey key=KeyFactory.getInstance(algorithm).generatePublic(
                        new X509EncodedKeySpec(rows.getBytes("public_key_spki")));
                Timestamp expiry=rows.getTimestamp("expires_at");
                return Optional.of(new GatewayKeyTrustState(tenantId,rows.getString("gateway_id"),
                        rows.getString("key_id"),rows.getLong("generation"),rows.getString("fingerprint"),
                        rows.getString("status"),key,rows.getTimestamp("valid_from").toInstant(),
                        expiry==null?null:expiry.toInstant()));
            }
        } catch(Exception failure) { throw new IllegalStateException("Failed to resolve tenant gateway signing key",failure); }
    }
    @Override public void register(TenantId tenantId,String gatewayId,String keyId,long generation,
            String fingerprint,String keyAlgorithm,byte[] spki,Instant validFrom,Instant expiresAt, String actorReference, String reason) {
        gatewayId=require(gatewayId); keyId=require(keyId); actorReference=require(actorReference); reason=require(reason);
        if(generation<1||spki==null||spki.length<32||spki.length>8192)throw new IllegalArgumentException("Invalid gateway key material");
        try {
            String actual="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));
            if(!actual.equals(fingerprint)) throw new IllegalArgumentException("Gateway key fingerprint does not match SPKI bytes");
        } catch(java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        if(!java.util.Set.of("Ed25519","EC","RSA").contains(keyAlgorithm))throw new IllegalArgumentException("Unsupported public-key algorithm");
        try {
            PublicKey publicKey=KeyFactory.getInstance(keyAlgorithm).generatePublic(new X509EncodedKeySpec(spki));
            if ("RSA".equals(keyAlgorithm)
                    && (!(publicKey instanceof java.security.interfaces.RSAKey rsa) || rsa.getModulus().bitLength()<2048))
                throw new IllegalArgumentException("Gateway RSA keys must be at least 2048 bits");
            if ("EC".equals(keyAlgorithm)
                    && (!(publicKey instanceof java.security.interfaces.ECPublicKey ec)
                    || ec.getParams().getCurve().getField().getFieldSize()<256))
                throw new IllegalArgumentException("Gateway EC keys must use a curve with at least 256-bit field size");
            if ("Ed25519".equals(keyAlgorithm)
                    && !("EdDSA".equalsIgnoreCase(publicKey.getAlgorithm()) || "Ed25519".equalsIgnoreCase(publicKey.getAlgorithm())))
                throw new IllegalArgumentException("SPKI bytes are not an Ed25519 public key");
        } catch(IllegalArgumentException invalid) { throw invalid; }
        catch(Exception invalid) { throw new IllegalArgumentException("SPKI bytes do not encode the declared public-key algorithm",invalid); }
        var connection=unitOfWork.currentConnection(tenantId);
        try(var gateway=connection.prepareStatement("""
                INSERT INTO access_control_gateway(tenant_id,gateway_id,display_name,status)
                VALUES(?,?,?,'ACTIVE') ON CONFLICT(tenant_id,gateway_id) DO NOTHING
                """)) {
            gateway.setObject(1,tenantId.value());gateway.setString(2,gatewayId);gateway.setString(3,gatewayId);gateway.executeUpdate();
        } catch(SQLException e){throw new IllegalStateException("Failed to register gateway principal",e);}
        try(var lock=connection.prepareStatement("SELECT gateway_id,status FROM access_control_gateway WHERE tenant_id=? AND gateway_id=? FOR UPDATE")) {
            lock.setObject(1,tenantId.value()); lock.setString(2,gatewayId);
            try(var rows=lock.executeQuery()) { if(!rows.next()) throw new IllegalStateException("Gateway registration disappeared"); if(!"ACTIVE".equals(rows.getString("status"))) throw new IllegalStateException("Gateway is not active for key enrollment"); }
            try(var latest=connection.prepareStatement("SELECT coalesce(max(generation),0) FROM access_control_gateway_signing_key WHERE tenant_id=? AND gateway_id=?")) {
                latest.setObject(1,tenantId.value()); latest.setString(2,gatewayId);
                try(var rows=latest.executeQuery()) { rows.next(); if(rows.getLong(1)+1!=generation) throw new IllegalStateException("Gateway key generation must advance exactly once"); }
            }
        } catch(SQLException e) { throw new IllegalStateException("Failed to lock gateway for key enrollment",e); }
        try(var key=connection.prepareStatement("""
                INSERT INTO access_control_gateway_signing_key
                  (tenant_id,gateway_id,key_id,generation,fingerprint,key_algorithm,public_key_spki,status,valid_from,expires_at)
                VALUES(?,?,?,?,?,?,?,'TRUSTED',?,?)
                """)) {
            key.setObject(1,tenantId.value());key.setString(2,gatewayId);key.setString(3,keyId);key.setLong(4,generation);
            key.setString(5,fingerprint);key.setString(6,keyAlgorithm);key.setBytes(7,spki);
            key.setTimestamp(8,Timestamp.from(validFrom));if(expiresAt==null)key.setNull(9,java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
            else key.setTimestamp(9,Timestamp.from(expiresAt));key.executeUpdate();
        } catch(SQLException e){throw new IllegalStateException("Failed to register gateway signing key",e);}
        appendAudit(tenantId,gatewayId,keyId,generation,generation==1?"REGISTERED":"ROTATED",null,"TRUSTED",validFrom,actorReference,reason);
    }
    @Override public boolean transition(TenantId tenantId,String gatewayId,String keyId,long generation,
            String expectedStatus,String nextStatus,Instant changedAt,String actorReference,String reason) {
        gatewayId=require(gatewayId); keyId=require(keyId); actorReference=require(actorReference); reason=require(reason);
        if(!java.util.Set.of("TRUSTED","SUSPENDED","REVOKED").contains(expectedStatus)
                ||!java.util.Set.of("TRUSTED","SUSPENDED","REVOKED").contains(nextStatus)
                ||expectedStatus.equals(nextStatus)
                ||!(expectedStatus.equals("TRUSTED")&&(nextStatus.equals("SUSPENDED")||nextStatus.equals("REVOKED"))
                ||expectedStatus.equals("SUSPENDED")&&(nextStatus.equals("TRUSTED")||nextStatus.equals("REVOKED"))))
            throw new IllegalArgumentException("Invalid gateway trust transition");
        var connection=unitOfWork.currentConnection(tenantId);
        try(var s=connection.prepareStatement("""
                UPDATE access_control_gateway_signing_key SET status=?
                 WHERE tenant_id=? AND gateway_id=? AND key_id=? AND generation=? AND status=?
                """)) {
            s.setString(1,nextStatus);s.setObject(2,tenantId.value());s.setString(3,gatewayId);
            s.setString(4,keyId);s.setLong(5,generation);s.setString(6,expectedStatus);
            if(s.executeUpdate()!=1)return false;
        } catch(SQLException e){throw new IllegalStateException("Failed to transition gateway signing key",e);}
        appendAudit(tenantId,gatewayId,keyId,generation,
                "REVOKED".equals(nextStatus)?"REVOKED":"SUSPENDED".equals(nextStatus)?"SUSPENDED":"RESUMED",
                expectedStatus,nextStatus,changedAt,actorReference,reason);
        return true;
    }
    private static String require(String value) {
        java.util.Objects.requireNonNull(value);
        String normalized=value.trim();
        if(normalized.isEmpty()||normalized.length()>512||normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Gateway registry values must be bounded non-blank text");
        return normalized;
    }
    private void appendAudit(TenantId tenantId,String gatewayId,String keyId,long generation,String action,
            String previous,String resulting,Instant at,String actorReference,String reason) {
        var c=unitOfWork.currentConnection(tenantId);
        try(var s=c.prepareStatement("""
                INSERT INTO access_control_gateway_trust_audit
                  (audit_id,tenant_id,gateway_id,key_id,generation,actor_reference,action,previous_status,resulting_status,occurred_at,reason)
                VALUES(?,?,?,?,?,?,?,?,?,?,?)
                """)) {
            s.setObject(1,UUID.randomUUID());s.setObject(2,tenantId.value());s.setString(3,gatewayId);
            s.setString(4,keyId);s.setLong(5,generation);s.setString(6,actorReference);
            s.setString(7,action);s.setString(8,previous);s.setString(9,resulting);
            s.setTimestamp(10,Timestamp.from(at));s.setString(11,reason);s.executeUpdate();
        } catch(SQLException e){throw new IllegalStateException("Failed to append gateway trust audit",e);}
    }
}
