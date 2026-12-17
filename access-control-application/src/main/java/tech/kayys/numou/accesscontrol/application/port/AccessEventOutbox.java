package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
/** Appends a public event using the active tenant-scoped transaction. */
@FunctionalInterface
public interface AccessEventOutbox {
    /** Implementations must fail if called outside the active transaction. */
    void append(TenantId tenantId, OutboxEntry entry);
}
