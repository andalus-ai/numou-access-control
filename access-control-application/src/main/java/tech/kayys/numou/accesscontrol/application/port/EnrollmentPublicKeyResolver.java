package tech.kayys.numou.accesscontrol.application.port;
import java.security.PublicKey;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge;
/** Resolves a candidate public key from trusted key custody, never from request payload data. */
@FunctionalInterface
public interface EnrollmentPublicKeyResolver {
    Optional<PublicKey> resolve(DeviceEnrollmentChallenge challenge);
}
