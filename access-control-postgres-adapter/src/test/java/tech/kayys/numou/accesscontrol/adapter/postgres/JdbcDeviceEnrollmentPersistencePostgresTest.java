package tech.kayys.numou.accesscontrol.adapter.postgres;

import static org.junit.jupiter.api.Assertions.*;
import java.io.InputStream;import java.nio.charset.StandardCharsets;import java.sql.Connection;import java.sql.DriverManager;
import java.sql.ResultSet;import java.sql.Statement;import java.time.Instant;import java.util.List;import java.util.UUID;
import java.util.concurrent.CountDownLatch;import java.util.concurrent.Executors;import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;import org.testcontainers.junit.jupiter.Container;import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.accesscontrol.domain.*;import tech.kayys.numou.foundation.domain.tenant.TenantId;

@Testcontainers(disabledWithoutDocker=true)
class JdbcDeviceEnrollmentPersistencePostgresTest {
    @Container static final PostgreSQLContainer<?> POSTGRES=new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("access_control").withUsername("postgres").withPassword("postgres");
    private static final TenantId TENANT=TenantId.of(UUID.fromString("a8f1c1a2-7d31-4d2c-8c51-8d14e9a81234"));
    private static final TenantId OTHER=TenantId.of(UUID.fromString("b8f1c1a2-7d31-4d2c-8c51-8d14e9a81234"));
    private static final Instant NOW=Instant.parse("2026-12-19T10:00:00Z");
    private JdbcAccessControlUnitOfWork unitOfWork;private JdbcAccessEnrollmentChallengeRepository challenges;
    private JdbcDeviceTrustBindingRepository bindings;

    @BeforeEach void prepare() throws Exception {
        try(Connection admin=adminConnection();Statement s=admin.createStatement()){
            s.execute("DROP TABLE IF EXISTS access_control_device_enrollment_challenge CASCADE");
            s.execute("DROP TABLE IF EXISTS access_control_device_trust_binding CASCADE");
            s.execute("DROP ROLE IF EXISTS access_app");
            String migration;
            try(InputStream in=getClass().getResourceAsStream("/db/migration/V2__device_enrollment_and_trust_bindings.sql")){
                assertNotNull(in);migration=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            }
            for(String sql:migration.split(";"))if(!sql.isBlank())s.execute(sql);
            s.execute("CREATE ROLE access_app LOGIN PASSWORD 'access_app'");
            s.execute("GRANT SELECT,INSERT,UPDATE ON access_control_device_enrollment_challenge,access_control_device_trust_binding TO access_app");
        }
        PGSimpleDataSource ds=new PGSimpleDataSource();ds.setUrl(POSTGRES.getJdbcUrl());ds.setUser("access_app");ds.setPassword("access_app");
        unitOfWork=new JdbcAccessControlUnitOfWork(ds);challenges=new JdbcAccessEnrollmentChallengeRepository(unitOfWork);
        bindings=new JdbcDeviceTrustBindingRepository(unitOfWork);
    }

    @Test void persistsChallengeAndTrustBindingWithTenantIsolation(){
        var challenge=challenge(TENANT,AccessDeviceId.generate(),1);
        unitOfWork.execute(TENANT,()->{challenges.insert(challenge);return null;});
        var loaded=unitOfWork.execute(TENANT,()->challenges.find(TENANT,challenge.id()).orElseThrow());
        assertEquals(challenge.nonceDigest(),loaded.nonceDigest());
        assertTrue(unitOfWork.execute(OTHER,()->challenges.find(OTHER,challenge.id()).isEmpty()));
        var trusted=trusted(challenge.deviceId(),1);
        unitOfWork.execute(TENANT,()->{bindings.insert(TENANT,trusted);return null;});
        assertEquals(0,unitOfWork.execute(OTHER,()->countBindings(OTHER)));
    }

    @Test void challengeConsumptionIsConditionalAndOneTime(){
        var challenge=challenge(TENANT,AccessDeviceId.generate(),1);
        unitOfWork.execute(TENANT,()->{challenges.insert(challenge);return null;});
        assertTrue(unitOfWork.execute(TENANT,()->challenges.consumeIfPending(TENANT,challenge.id(),NOW)));
        assertFalse(unitOfWork.execute(TENANT,()->challenges.consumeIfPending(TENANT,challenge.id(),NOW)));
    }

    @Test void rollbackRestoresChallengeAndTrustInsertTogether(){
        var challenge=challenge(TENANT,AccessDeviceId.generate(),1);
        unitOfWork.execute(TENANT,()->{challenges.insert(challenge);return null;});
        assertThrows(IllegalStateException.class,()->unitOfWork.execute(TENANT,()->{
            assertTrue(challenges.consumeIfPending(TENANT,challenge.id(),NOW));
            bindings.insert(TENANT,trusted(challenge.deviceId(),1));
            throw new IllegalStateException("simulate failure before commit");
        }));
        assertEquals(DeviceEnrollmentChallengeStatus.PENDING,unitOfWork.execute(TENANT,
            ()->challenges.find(TENANT,challenge.id()).orElseThrow().status()));
        assertEquals(0,unitOfWork.execute(TENANT,()->countBindings(TENANT)));
    }

    @Test void concurrentChallengeConsumptionHasExactlyOneWinner() throws Exception {
        var challenge=challenge(TENANT,AccessDeviceId.generate(),1);
        unitOfWork.execute(TENANT,()->{challenges.insert(challenge);return null;});
        var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{
            var tasks=List.of(pool.submit(()->consumeAfter(start,challenge)),pool.submit(()->consumeAfter(start,challenge)));
            start.countDown();
            boolean a=tasks.get(0).get(10,TimeUnit.SECONDS);boolean b=tasks.get(1).get(10,TimeUnit.SECONDS);
            assertNotEquals(a,b);
        }finally{pool.shutdownNow();}
    }

    @Test void databaseRejectsSecondTrustedGenerationForSameDevice(){
        var device=AccessDeviceId.generate();
        unitOfWork.execute(TENANT,()->{bindings.insert(TENANT,trusted(device,1));return null;});
        assertThrows(IllegalStateException.class,()->unitOfWork.execute(TENANT,()->{
            bindings.insert(TENANT,trusted(device,2));return null;
        }));
        assertEquals(1,unitOfWork.execute(TENANT,()->countBindings(TENANT)));
    }

    private boolean consumeAfter(CountDownLatch start,DeviceEnrollmentChallenge challenge)throws Exception{
        assertTrue(start.await(5,TimeUnit.SECONDS));
        return unitOfWork.execute(TENANT,()->challenges.consumeIfPending(TENANT,challenge.id(),NOW));
    }
    private long countBindings(TenantId tenant){
        try(var statement=unitOfWork.currentConnection(tenant).createStatement();
            ResultSet rows=statement.executeQuery("SELECT count(*) FROM access_control_device_trust_binding")){
            rows.next();return rows.getLong(1);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private DeviceEnrollmentChallenge challenge(TenantId tenant,AccessDeviceId device,long generation){
        return DeviceEnrollmentChallenge.issue(tenant,DeviceEnrollmentChallengeId.generate(),device,
            new DeviceKeyReference("kms://access/key/"+generation),
            new DeviceKeyFingerprint("sha256:"+"a".repeat(64)),generation,"operator:1","nonce-ref:"+UUID.randomUUID(),
            "sha256:"+"b".repeat(64),NOW.minusSeconds(10),NOW.plusSeconds(120));
    }
    private DeviceTrustBinding trusted(AccessDeviceId device,long generation){
        return DeviceTrustBinding.pending(device,new DeviceKeyReference("kms://access/key/"+generation),
            new DeviceKeyFingerprint("sha256:"+String.format("%064x",generation+1)),generation,NOW,null).trust();
    }
    private Connection adminConnection()throws Exception{
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
    }
}