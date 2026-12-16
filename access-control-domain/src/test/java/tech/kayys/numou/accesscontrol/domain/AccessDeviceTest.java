package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AccessDeviceTest {
    private final FacilityId facilityId = FacilityId.generate();

    @Test
    void registersMultiRoleDeviceWithExplicitReaderModes() {
        AccessDevice device = AccessDevice.draft(facilityId, "Lobby unit",
            Set.of(DeviceCapability.READER, DeviceCapability.CONTROLLER),
            Set.of(CredentialPresentationMode.CARD, CredentialPresentationMode.NFC));
        assertTrue(device.supports(DeviceCapability.READER));
        assertTrue(device.supports(DeviceCapability.CONTROLLER));
        assertEquals(2, device.presentationModes().size());
    }

    @Test
    void rejectsMissingCapabilitiesAndInvalidReaderModes() {
        assertThrows(IllegalArgumentException.class, () -> AccessDevice.draft(facilityId, "Empty",
            Set.of(), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> AccessDevice.draft(facilityId, "Reader",
            Set.of(DeviceCapability.READER), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> AccessDevice.draft(facilityId, "Controller",
            Set.of(DeviceCapability.CONTROLLER), Set.of(CredentialPresentationMode.PIN)));
    }

    @Test
    void lifecycleIsImmutableAndRetirementIsTerminal() {
        AccessDevice draft = AccessDevice.draft(facilityId, "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.QR));
        AccessDevice active = draft.activate();
        AccessDevice suspended = active.suspend();
        AccessDevice retired = suspended.retire();
        assertEquals(AccessDeviceStatus.DRAFT, draft.status());
        assertEquals(AccessDeviceStatus.ACTIVE, active.status());
        assertEquals(AccessDeviceStatus.SUSPENDED, suspended.status());
        assertEquals(AccessDeviceStatus.RETIRED, retired.status());
        assertThrows(IllegalStateException.class, retired::activate);
    }

    @Test
    void capabilitiesAndModesAreImmutable() {
        AccessDevice device = AccessDevice.draft(facilityId, "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.CARD));
        assertThrows(UnsupportedOperationException.class,
            () -> device.capabilities().add(DeviceCapability.CONTROLLER));
        assertThrows(UnsupportedOperationException.class,
            () -> device.presentationModes().clear());
    }
}
