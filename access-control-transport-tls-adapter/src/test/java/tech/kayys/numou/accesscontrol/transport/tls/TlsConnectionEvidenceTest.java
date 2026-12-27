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

    @Test
    void rejectsExpiredAtCreationSession() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        assertThrows(IllegalArgumentException.class, () -> new TlsConnectionEvidence(
                "connection-1", "chain-1", List.of(new StubCertificate()), "binding-1", "session-1",
                now, now));
    }

    private static final class StubCertificate extends java.security.cert.X509Certificate {
        @Override public void checkValidity() {}
        @Override public void checkValidity(java.util.Date date) {}
        @Override public int getVersion() { return 3; }
        @Override public java.math.BigInteger getSerialNumber() { return java.math.BigInteger.ONE; }
        @Override public java.security.Principal getIssuerDN() { return () -> "issuer"; }
        @Override public java.security.Principal getSubjectDN() { return () -> "subject"; }
        @Override public java.util.Date getNotBefore() { return new java.util.Date(0); }
        @Override public java.util.Date getNotAfter() { return new java.util.Date(Long.MAX_VALUE); }
        @Override public byte[] getTBSCertificate() { return new byte[0]; }
        @Override public byte[] getSignature() { return new byte[0]; }
        @Override public String getSigAlgName() { return "none"; }
        @Override public String getSigAlgOID() { return "0.0"; }
        @Override public byte[] getSigAlgParams() { return null; }
        @Override public boolean[] getIssuerUniqueID() { return null; }
        @Override public boolean[] getSubjectUniqueID() { return null; }
        @Override public boolean[] getKeyUsage() { return null; }
        @Override public int getBasicConstraints() { return -1; }
        @Override public byte[] getEncoded() { return new byte[0]; }
        @Override public void verify(java.security.PublicKey key) {}
        @Override public void verify(java.security.PublicKey key, String sigProvider) {}
        @Override public String toString() { return "stub"; }
        @Override public java.security.PublicKey getPublicKey() { return null; }
        @Override public boolean hasUnsupportedCriticalExtension() { return false; }
        @Override public java.util.Set<String> getCriticalExtensionOIDs() { return null; }
        @Override public java.util.Set<String> getNonCriticalExtensionOIDs() { return null; }
        @Override public byte[] getExtensionValue(String oid) { return null; }
    }
}
