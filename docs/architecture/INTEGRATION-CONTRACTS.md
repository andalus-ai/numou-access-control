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