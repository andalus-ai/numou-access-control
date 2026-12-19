package tech.kayys.numou.accesscontrol.application.port;
/** Secure random challenge source. Implementations must use a CSPRNG and return only a digest for persistence. */
@FunctionalInterface
public interface EnrollmentChallengeMaterialProvider {
    EnrollmentChallengeMaterial issue();
}