package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.DeviceTrustBindingRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.sql.SQLException;import java.sql.Timestamp;

/** JDBC persistence for verified device key generations. */
public final class JdbcDeviceTrustBindingRepository implements DeviceTrustBindingRepository {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    public JdbcDeviceTrustBindingRepository(JdbcAccessControlUnitOfWork unitOfWork){
        this.unitOfWork=java.util.Objects.requireNonNull(unitOfWork);
    }
    @Override public void insert(TenantId tenantId,DeviceTrustBinding binding){
        if(binding.status()!=DeviceTrustStatus.TRUSTED)
            throw new IllegalArgumentException("Only proof-verified TRUSTED bindings may be inserted");
        var connection=unitOfWork.currentConnection(tenantId);
        try(var statement=connection.prepareStatement("""
            INSERT INTO access_control_device_trust_binding
              (tenant_id,device_id,key_generation,key_reference,key_fingerprint,status,valid_from,expires_at)
            VALUES (?,?,?,?,?,?,?,?)
            """)){
            statement.setObject(1,tenantId.value());statement.setObject(2,binding.deviceId().value());
            statement.setLong(3,binding.generation());statement.setString(4,binding.keyReference().value());
            statement.setString(5,binding.fingerprint().value());statement.setString(6,binding.status().name());
            statement.setTimestamp(7,Timestamp.from(binding.validFrom()));
            if(binding.expiresAt().isPresent())statement.setTimestamp(8,Timestamp.from(binding.expiresAt().orElseThrow()));
            else statement.setNull(8,java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
            statement.executeUpdate();
        }catch(SQLException failure){throw new IllegalStateException("Failed to insert device trust binding",failure);}
    }
}