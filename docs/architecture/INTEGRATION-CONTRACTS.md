# Ecosystem Integration Contracts

## General rules

- Integrations use documented public APIs, application ports or versioned events.
- Never access another capability's private classes, database tables or migrations.
- Carry tenant, actor/service principal, correlation, causation and idempotency context where applicable.
- Resolve external references through an authenticated, tenant-scoped contract. An identifier alone is not proof of identity or permission.
- Define timeout, retry, duplicate, ordering, schema evolution and unavailable-provider behavior.
- Keep inbound integrations optional unless a deployment explicitly requires them.

## Expected relationships

| Producer / owner | Information consumed by Access Control | Expected interaction |
|---|---|---|
| Numou Core | Tenant context, shared infrastructure contracts, event facilities | Published framework contracts |
| Identity | Stable subject/person/organization references and lifecycle facts | Public API/events; no shared identity tables |
| Security | Authentication and authorization for administrators, operators and service clients | Standard security integration |
| Workforce | Employment/worker lifecycle and relevant assignment changes | Versioned lifecycle events/API |
| Customer | Resident, guest or customer subject lifecycle where enabled | Optional versioned integration |
| Workflow | Approval result for access requests or exceptional grants | Correlated workflow contract |
| Notification | Delivery of alarms, alerts and access notifications | Outbound event/notification contract |
| History | Ecosystem-level history ingestion where applicable | Published event contract; local access facts remain owned here |

These are intended boundaries, not verified existing API names or artifact coordinates. M1 must inspect each destination repository and bind to contracts that actually exist.

## Candidate outbound events

Event names below are semantic proposals, not finalized schemas:
- access.credential.provisioned.v1
- access.credential.activated.v1
- access.credential.suspended.v1
- access.credential.revoked.v1
- access.assignment.created.v1
- access.assignment.revoked.v1
- access.decision.recorded.v1
- access.actuation.requested.v1
- access.actuation.acknowledged.v1
- access.device.health.changed.v1
- access.device.configuration.sync.failed.v1
- access.override.activated.v1

Before publication, each event needs a schema, owner, tenant semantics, event identity, occurred/recorded times, correlation/causation, versioning and privacy classification.

## Candidate inbound facts

- Subject/person/organization lifecycle changes from Identity.
- Employment and assignment lifecycle from Workforce.
- Approved access-request outcome from Workflow.
- Optional resident/guest lifecycle from Customer.
- Device/provider observations from registered adapters.

Inbound facts must be authenticated, tenant-scoped, validated, idempotent and safe under replay. Do not grant physical access solely because an upstream lifecycle event says that a person exists or is employed.

## Provisioning and revocation flow

1. An authorized application command or accepted upstream lifecycle fact initiates provisioning.
2. Access validates tenant, subject reference, policy, approval and requested scope.
3. Assignment and credential state changes are persisted atomically with durable publication intent where supported.
4. Device synchronization is dispatched asynchronously and tracked independently.
5. Controller/provider acknowledgement is recorded; failed or stale synchronization is visible and reconciled.
6. Revocation takes priority over stale grants and is propagated to relevant controllers with bounded retry and alerting.

## Contract compatibility

Use additive schema evolution where possible. Breaking changes require a new contract version, consumer inventory, migration plan and compatibility tests. Do not use internal database entities as integration DTOs.

## Access Control lifecycle event contracts (M1.12)

The domain publishes versioned Numou BusinessEvent payloads through the shared Event Domain and Event Envelope contracts:

| Event type | Meaning | Does not mean |
|---|---|---|
| access-control.actuation.requested | A release request was created for a controller | Command delivered, controller accepted, lock moved |
| access-control.controller.acknowledged | A controller adapter normalized an ACCEPTED or REJECTED response | Physical lock/door state changed |
| access-control.access-point.state-observed | A sensor adapter reported independent lock and door states | A person crossed the access boundary |

All three contracts are version 1. Event payload identity and occurrence time must match EventEnvelope metadata. Tenant identity must match metadata tenantId. Controller and sensor facts retain source occurredAt and platform receivedAt independently. Event payloads contain identifiers and normalized values only, never raw card/PIN/biometric material, provider secrets or unfiltered vendor payloads.

## Shared event reliability and tenant scope

Use Numou Core's existing numou-event-domain and numou-reliability capabilities. The intended public contracts are EventEnvelope, EventMetadata, EventVersion, OutboxEntry, OutboxStorePort, InboxStorePort, IdempotencyStorePort, InboxProcessor and OutboxRelayService. The PostgreSQL reliability adapter is the persistence implementation; Access Control must not create a parallel outbox/inbox schema or relay framework.

The current shared InboxStorePort takes a single eventId string and does not accept tenantId separately. Access Control therefore supplies AccessEventInboxKey.storageKey(), a stable tenant UUID + event UUID composite key, rather than a bare event UUID. The event envelope tenant is still independently validated before handler execution. Idempotency keys must similarly be scoped with tenant and operation identity.

Outbox append must occur in the same transaction as the originating access state change. Inbox business effects and completion must be transactionally coordinated where possible, using the shared lease/token fencing contract. Delivery is at-least-once; all handlers and projections must remain idempotent. M1.14 adds a JDBC audit adapter that claims caller idempotency through the shared `platform_idempotency` table and appends decision audit rows in one tenant-scoped database transaction. M1.15 appends decision events through the shared outbox using the same JDBC connection. The host must apply Core reliability migrations V100–V102 before enabling these adapters.


## Transactional outbox publication (M1.15)

Decision evaluation writes the immutable audit, completes the shared platform idempotency claim and appends AccessDecisionRecorded to Numou Core's canonical platform_outbox through JdbcOutboxAppendPort. The appender receives the connection owned by JdbcAccessControlUnitOfWork; it does not own transaction lifecycle. An append failure rolls back the audit and idempotency completion with the decision transaction. A replay returns the original audit and emits no new event.

The host registers AccessDecisionRecorded, AccessActuationRequested, ControllerAccessAcknowledged and AccessPointStateObserved in Core's EventTypeRegistry when their producers are enabled, and supplies the shared JSON serializer and relay. The host applies Core reliability migrations V100–V102. Access Control does not create an outbox table, serializer, relay or broker publisher.

The decision-recorded event means only that an authorization decision was durably recorded. It does not mean a controller received a command, a lock moved, a door opened or a person entered. Controller acknowledgement and sensor observation remain distinct events. Delivery is at-least-once; consumers must deduplicate through shared inbox/idempotency contracts.


## Inbound controller and sensor events (M1.16)

Inbound ControllerAccessAcknowledged and AccessPointStateObserved envelopes are accepted only when trusted tenant context, envelope metadata tenant, payload tenant and metadata/payload event IDs agree. Processing uses Core InboxStorePort with AccessEventInboxKey tenant-qualified storage keys and lease-token-fenced completion.

Core's current inbox adapter uses its own reactive Pool and has no caller-owned-connection transaction API. Therefore Access Control domain handlers must persist the domain effect and a unique tenant/event processing receipt in one domain transaction. This receipt makes replay safe if the process crashes after domain commit but before inbox markHandled. Device authentication, authoritative device/request/access-point ownership validation and stale-event ordering are host handler responsibilities; no production consumer is complete until those adapters and recovery tests exist.

Controller acknowledgement and sensor observation are separate facts. Neither proves person passage or entry.
