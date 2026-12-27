package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;
@FunctionalInterface public interface GatewayEnrollmentProofVerifier {
 boolean verify(GatewayEnrollmentChallenge challenge,byte[] signature);
}
