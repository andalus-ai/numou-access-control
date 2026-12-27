package tech.kayys.numou.accesscontrol.adapter.postgres;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class VerificationChallengeMigrationContractTest {
    private String migration() throws IOException {
        try (var input = getClass().getResourceAsStream("/db/migration/V3__verification_challenge_consumption.sql")) {
            assertNotNull(input, "M1.11 migration must be on the test classpath");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void challengeAndAssertionAreTenantScopedAndSingleUse() throws Exception {
        String sql = migration();
        assertTrue(sql.contains("PRIMARY KEY (tenant_id, challenge_id)"));
        assertTrue(sql.contains("UNIQUE (tenant_id, nonce_digest)"));
        assertTrue(sql.contains("PRIMARY KEY (tenant_id, assertion_id)"));
        assertTrue(sql.contains("UNIQUE (tenant_id, challenge_id)"));
    }

    @Test
    void idempotencyKeyIsUniqueAcrossAllChallengesWithinTenant() throws Exception {
        String sql = migration();
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS access_control_verification_consumption_idempotency"));
        assertTrue(sql.contains("PRIMARY KEY (tenant_id, idempotency_key)"));
        assertTrue(sql.contains("request_fingerprint varchar(128) NOT NULL"));
    }

    @Test
    void everySensitiveTableEnforcesTenantRowLevelSecurity() throws Exception {
        String sql = migration();
        for (String table : new String[] {
            "access_control_verification_challenge",
            "access_control_verification_assertion",
            "access_control_verification_consumption_idempotency"
        }) {
            assertTrue(sql.contains("ALTER TABLE " + table + " ENABLE ROW LEVEL SECURITY"));
            assertTrue(sql.contains("ALTER TABLE " + table + " FORCE ROW LEVEL SECURITY"));
            assertTrue(sql.contains("USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)"));
        }
    }
}
