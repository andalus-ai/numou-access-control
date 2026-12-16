package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class CredentialTest {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");
    private final TenantId tenantId = TenantId.generate();
    private final AccessSubjectRef subject = AccessSubjectRef.person(nullSafePersonRef());

    private static tech.kayys.numou.foundation.domain.ref.PersonRef nullSafePersonRef() {
        return new tech.kayys.numou.foundation.domain.ref.PersonRef(
            java.util.UUID.randomUUID());
    }

    private Credential provisioned() {
        return Credential.provisioned(tenantId, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://provider/credential/opaque-123"), START, END);
    }

    @Test
    void provisionsWithoutStoringAuthenticatorPayload() {
        Credential credential = provisioned();
        assertEquals(CredentialStatus.PROVISIONED, credential.status());
        assertEquals(subject, credential.subject());
        assertEquals(CredentialType.PHYSICAL_CARD, credential.type());
        assertEquals("vault://provider/credential/opaque-123", credential.materialRef().value());
        assertFalse(credential.isUsableAt(START));
    }

    @Test
    void enforcesValidityWindowAndLifecycle() {
        Credential draft = provisioned();
        assertThrows(IllegalStateException.class, () -> draft.activate(START.minusSeconds(1)));
        Credential active = draft.activate(START);
        assertTrue(active.isUsableAt(START));
        assertTrue(active.isUsableAt(END.minusNanos(1)));
        assertFalse(active.isUsableAt(END));
        assertFalse(active.isUsableAt(START.minusNanos(1)));
        Credential suspended = active.suspend();
        assertFalse(suspended.isUsableAt(START.plusSeconds(1)));
        assertEquals(CredentialStatus.PROVISIONED, draft.status());
        assertEquals(CredentialStatus.ACTIVE, active.status());
    }

    @Test
    void expiryIsExplicitAndTerminal() {
        Credential active = provisioned().activate(START);
        assertThrows(IllegalStateException.class, () -> active.expire(END.minusNanos(1)));
        Credential expired = active.expire(END);
        assertEquals(CredentialStatus.EXPIRED, expired.status());
        assertThrows(IllegalStateException.class, expired::revoke);
        assertThrows(IllegalStateException.class, () -> expired.replaceWith(CredentialId.generate()));
    }

    @Test
    void supportsRevocationAndReplacementAsDistinctTerminalTransitions() {
        Credential credential = provisioned();
        Credential revoked = credential.revoke();
        assertEquals(CredentialStatus.REVOKED, revoked.status());
        assertThrows(IllegalStateException.class, revoked::activate);

        Credential replaced = credential.replaceWith(CredentialId.generate());
        assertEquals(CredentialStatus.REPLACED, replaced.status());
        assertNotNull(replaced.replacementId());
        assertThrows(IllegalStateException.class, () -> replaced.replaceWith(CredentialId.generate()));
    }

    @Test
    void rejectsInvalidExpiryAndReplacementIdentity() {
        assertThrows(IllegalArgumentException.class, () -> Credential.provisioned(
            tenantId, subject, CredentialType.PIN, new CredentialMaterialRef("vault://pin/1"), START, START));
        Credential credential = provisioned();
        assertThrows(IllegalArgumentException.class, () -> credential.replaceWith(credential.id()));
        assertThrows(IllegalArgumentException.class, () -> new CredentialMaterialRef(" "));
    }

    @Test
    void supportsNonExpiringCredentials() {
        Credential credential = Credential.provisioned(tenantId, subject, CredentialType.BIOMETRIC_ASSERTION,
            new CredentialMaterialRef("provider://biometric/assertion/42"), START, null).activate(START);
        assertTrue(credential.isUsableAt(Instant.parse("2099-01-01T00:00:00Z")));
    }
}
