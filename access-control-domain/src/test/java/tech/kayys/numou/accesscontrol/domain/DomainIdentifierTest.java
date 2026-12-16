package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.OrganizationRef;
import tech.kayys.numou.foundation.domain.ref.PersonRef;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DomainIdentifierTest {

    @Test
    void identifiersRoundTripFromUuidAndString() {
        UUID value = UUID.randomUUID();

        assertEquals(value, FacilityId.of(value).value());
        assertEquals(value, SpaceId.of(value.toString()).value());
        assertEquals(value, AccessPointId.of(value).value());
        assertEquals(value, CredentialId.of(value.toString()).value());
    }

    @Test
    void identifiersRejectNullValues() {
        assertAll(
            () -> assertThrows(NullPointerException.class, () -> new FacilityId(null)),
            () -> assertThrows(NullPointerException.class, () -> new SpaceId(null)),
            () -> assertThrows(NullPointerException.class, () -> new AccessPointId(null)),
            () -> assertThrows(NullPointerException.class, () -> new CredentialId(null))
        );
    }

    @Test
    void accessSubjectKeepsIdentityReferencesTyped() {
        PersonRef person = PersonRef.generate();
        OrganizationRef organization = OrganizationRef.generate();

        assertEquals(person, ((AccessSubjectRef.Person) AccessSubjectRef.person(person)).reference());
        assertEquals(organization,
            ((AccessSubjectRef.Organization) AccessSubjectRef.organization(organization)).reference());
    }

    @Test
    void accessSubjectRejectsNullReferences() {
        assertAll(
            () -> assertThrows(NullPointerException.class, () -> new AccessSubjectRef.Person(null)),
            () -> assertThrows(NullPointerException.class, () -> new AccessSubjectRef.Organization(null))
        );
    }
}
