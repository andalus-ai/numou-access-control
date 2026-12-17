package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.domain.AccessAttemptId;
import tech.kayys.numou.accesscontrol.domain.AccessPolicyId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class EvaluateAccessCommandTest {
    @Test
    void trimsAndValidatesIdempotencyMetadata() {
        var command = new EvaluateAccessCommand(
            TenantId.of(UUID.randomUUID()), AccessPolicyId.generate(),
            AccessAttemptId.generate(), " correlation ", " key ", Instant.parse("2026-01-01T00:00:00Z"));
        assertEquals("correlation", command.correlationId());
        assertEquals("key", command.idempotencyKey());
    }

    @Test
    void rejectsBlankIdempotencyKey() {
        assertThrows(IllegalArgumentException.class, () -> new EvaluateAccessCommand(
            TenantId.of(UUID.randomUUID()), AccessPolicyId.generate(),
            AccessAttemptId.generate(), "correlation", " ", Instant.now()));
    }
}
