package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentChallengeRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.sql.ResultSet;import java.sql.SQLException;import java.sql.Timestamp;
import java.time.Instant;import java.util.Optional;import java.util.UUID;

/** JDBC persistence for one-time enrollment challenges; all calls require the active tenant UnitOfWork. */
public final class JdbcAccessEnrollmentChallengeRepository implements DeviceEnrollmentChallengeRepository {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    public JdbcAccessEnrollmentChallengeRepository(JdbcAccessControlUnitOfWork unitOfWork){
        this.unitOfWork=java.util.Objects.requireNonNull(unitOfWork);
    }
    @Override public void insert(DeviceEnrollmentChallenge challenge){
        var connection=unitOfWork.currentConnection(challenge.tenantId());
        try(var statement=connection.prepareStatement("""
            INSERT INTO access_control_device_enrollment_challenge
              (tenant_id,challenge_id,device_id,key_reference,key_fingerprint,key_generation,
               operator_reference,nonce_reference,nonce_digest,issued_at,expires_at,status)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,'PENDING')
            """)){
            int i=1;statement.setObject(i++,challenge.tenantId().value());statement.setObject(i++,challenge.id().value());
            statement.setObject(i++,challenge.deviceId().value());statement.setString(i++,challenge.keyReference().value());
            statement.setString(i++,challenge.fingerprint().value());statement.setLong(i++,challenge.generation());
            statement.setString(i++,challenge.operatorReference());statement.setString(i++,challenge.nonceReference());
            statement.setString(i++,challenge.nonceDigest());statement.setTimestamp(i++,Timestamp.from(challenge.issuedAt()));
            statement.setTimestamp(i,Timestamp.from(challenge.expiresAt()));statement.executeUpdate();
        }catch(SQLException failure){throw persistenceFailure("insert device enrollment challenge",failure);}
    }
    @Override public Optional<DeviceEnrollmentChallenge> find(TenantId tenantId,DeviceEnrollmentChallengeId challengeId){
        var connection=unitOfWork.currentConnection(tenantId);
        try(var statement=connection.prepareStatement("""
            SELECT * FROM access_control_device_enrollment_challenge
             WHERE tenant_id=? AND challenge_id=?
            """)){
            statement.setObject(1,tenantId.value());statement.setObject(2,challengeId.value());
            try(ResultSet row=statement.executeQuery()){return row.next()?Optional.of(map(row)):Optional.empty();}
        }catch(SQLException failure){throw persistenceFailure("load device enrollment challenge",failure);}
    }
    @Override public boolean consumeIfPending(TenantId tenantId,DeviceEnrollmentChallengeId challengeId,Instant consumedAt){
        var connection=unitOfWork.currentConnection(tenantId);
        try(var statement=connection.prepareStatement("""
            UPDATE access_control_device_enrollment_challenge
               SET status='CONSUMED', consumed_at=?
             WHERE tenant_id=? AND challenge_id=? AND status='PENDING'
               AND issued_at<=? AND expires_at>?
            """)){
            Timestamp now=Timestamp.from(consumedAt);statement.setTimestamp(1,now);
            statement.setObject(2,tenantId.value());statement.setObject(3,challengeId.value());
            statement.setTimestamp(4,now);statement.setTimestamp(5,now);
            return statement.executeUpdate()==1;
        }catch(SQLException failure){throw persistenceFailure("consume device enrollment challenge",failure);}
    }
    private static DeviceEnrollmentChallenge map(ResultSet row)throws SQLException{
        return DeviceEnrollmentChallenge.restore(TenantId.of(row.getObject("tenant_id",UUID.class)),
            new DeviceEnrollmentChallengeId(row.getObject("challenge_id",UUID.class)),
            AccessDeviceId.of(row.getObject("device_id",UUID.class)),
            new DeviceKeyReference(row.getString("key_reference")),
            new DeviceKeyFingerprint(row.getString("key_fingerprint")),row.getLong("key_generation"),
            row.getString("operator_reference"),row.getString("nonce_reference"),row.getString("nonce_digest"),
            row.getTimestamp("issued_at").toInstant(),row.getTimestamp("expires_at").toInstant(),
            DeviceEnrollmentChallengeStatus.valueOf(row.getString("status")));
    }
    private static IllegalStateException persistenceFailure(String operation,SQLException cause){
        return new IllegalStateException("Failed to "+operation,cause);
    }
}