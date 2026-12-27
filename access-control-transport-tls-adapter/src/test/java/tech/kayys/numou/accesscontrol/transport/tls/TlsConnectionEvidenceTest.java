package tech.kayys.numou.accesscontrol.transport.tls;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TlsConnectionEvidenceTest {
    @Test
    void rejectsMissingPeerCertificateChain() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        assertThrows(IllegalArgumentException.class, () -> new TlsConnectionEvidence(
                "connection-1", "chain-1", List.of(), "binding-1", "session-1",
                now, now.plusSeconds(60)));
    }
}
