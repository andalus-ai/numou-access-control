package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge;
/** Verifies device proof against the registered public identity through a trusted crypto/KMS adapter. */
@FunctionalInterface
public interface DeviceEnrollmentProofVerifier {
    boolean verify(DeviceEnrollmentChallenge challenge, byte[] signature);
}