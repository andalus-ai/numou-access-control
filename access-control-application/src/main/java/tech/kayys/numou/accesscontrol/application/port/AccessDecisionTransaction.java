package tech.kayys.numou.accesscontrol.application.port;

import java.util.function.Supplier;

/**
 * Executes the enclosed decision/audit operation atomically.
 * Production adapters must bind this to the same transaction used by the
 * audit repository and any future shared Numou outbox append.
 */
@FunctionalInterface
public interface AccessDecisionTransaction {
    <T> T execute(Supplier<T> work);
}
