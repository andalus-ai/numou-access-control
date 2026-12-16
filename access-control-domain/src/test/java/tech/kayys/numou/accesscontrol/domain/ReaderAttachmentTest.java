package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class ReaderAttachmentTest {
    private final FacilityId facilityId = FacilityId.generate();
    private final SpaceId spaceId = SpaceId.generate();

    @Test
    void attachesReaderToAccessPointOnSameFacility() {
        AccessPoint point = AccessPoint.draft(facilityId, spaceId, "Front door",
            AccessPointType.DOOR, AccessDirection.BIDIRECTIONAL, ReleaseSafetyMode.SITE_ENGINEERED);
        AccessDevice reader = AccessDevice.draft(facilityId, "Entry reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.NFC));
        ReaderAttachment attachment = ReaderAttachment.attach(point.activate(), reader.activate(),
            ReaderPosition.ENTRY_SIDE);
        assertEquals(point.id(), attachment.accessPointId());
        assertEquals(reader.id(), attachment.deviceId());
    }

    @Test
    void rejectsNonReaderAndCrossFacilityDevices() {
        AccessPoint point = AccessPoint.draft(facilityId, spaceId, "Front door",
            AccessPointType.DOOR, AccessDirection.ENTRY, ReleaseSafetyMode.SITE_ENGINEERED);
        AccessDevice controller = AccessDevice.draft(facilityId, "Panel",
            Set.of(DeviceCapability.CONTROLLER), Set.of());
        AccessDevice foreignReader = AccessDevice.draft(FacilityId.generate(), "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.CARD));
        assertThrows(IllegalArgumentException.class,
            () -> ReaderAttachment.attach(point, controller, ReaderPosition.ENTRY_SIDE));
        assertThrows(IllegalArgumentException.class,
            () -> ReaderAttachment.attach(point, foreignReader, ReaderPosition.ENTRY_SIDE));
    }

    @Test
    void rejectsRetiredEndpoints() {
        AccessPoint point = AccessPoint.draft(facilityId, spaceId, "Front door",
            AccessPointType.DOOR, AccessDirection.ENTRY, ReleaseSafetyMode.SITE_ENGINEERED).retire();
        AccessDevice reader = AccessDevice.draft(facilityId, "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.CARD));
        assertThrows(IllegalStateException.class,
            () -> ReaderAttachment.attach(point, reader, ReaderPosition.ENTRY_SIDE));
        AccessDevice retiredReader = AccessDevice.draft(facilityId, "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.CARD)).retire();
        assertThrows(IllegalStateException.class,
            () -> ReaderAttachment.attach(AccessPoint.draft(facilityId, spaceId, "Door",
                AccessPointType.DOOR, AccessDirection.ENTRY, ReleaseSafetyMode.SITE_ENGINEERED),
                retiredReader, ReaderPosition.ENTRY_SIDE));
    }
}
