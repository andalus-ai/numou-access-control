# Capability Map and Ownership

## Capability ownership

| Capability | Owns | Explicitly does not own |
|---|---|---|
| Facility topology | Access-relevant sites, buildings, floors, zones, rooms and relationships | Full CAD/BIM, lease/property management or general asset registry |
| Access point | Controlled boundary, door/gate/turnstile and logical entry/exit points | Physical building design or fire-safety engineering |
| Credential | Physical-access authenticator registration and lifecycle | Canonical person identity, passwords or general IdP credentials |
| Access assignment | Link between a subject reference, credential and permitted scope | Employment or customer lifecycle |
| Access policy | Rules governing physical entry | General application RBAC |
| Decision engine | Explainable grant/deny/indeterminate evaluation | Direct hardware actuation |
| Device registry | Logical reader/controller/lock/sensor identity and associations | General IoT device fleet management |
| Provider integration | Protocol/vendor translation and device command/observation | Domain policy decisions |
| Visitor access | Temporary access lifecycle and sponsor relationship | General CRM, reservations or guest profile master |
| Access event and audit | Physical access attempts, decisions, overrides and synchronization history | Replacing enterprise-wide history/audit infrastructure |
| Monitoring | Device health, synchronization lag, alarms and operational projections | Authoritative access policy state |

## Planned module seams

These are logical capability seams. They should become separate build modules only when dependency, release, test or reuse boundaries justify them.

- access-domain: pure domain model and invariants.
- access-application: use cases and application ports.
- access-contracts: versioned public API/event contracts intended for external consumers.
- access-policy: policy model and evaluation.
- access-credential: credential types, registration and lifecycle.
- access-facility: facility topology and access points.
- access-device: logical devices, associations and synchronization state.
- access-provider-spi: hardware/provider extension contracts.
- access-provider-*: independently maintained protocol/vendor adapters.
- access-persistence-*: persistence adapters and migrations, if multiple stores are justified.
- access-runtime: composition, deployment and operations.
- access-testkit: reusable contract fixtures and simulators, if justified.

Do not create empty Maven modules solely to match this list. M1 must validate actual dependency and release boundaries before the build topology is committed.

## Dependency direction

Domain code depends on neither runtime nor infrastructure. Application code depends on domain and intentional public contracts. Provider adapters implement application/provider ports. Numou Core supplies shared published framework contracts. Identity, Security, Workforce and optional vertical capabilities integrate through public APIs and versioned events.

Domain modules must not depend on Core runtime, Quarkus/CDI, persistence frameworks, message brokers, HTTP clients or hardware SDKs. Adapters implement ports.

## Adjacent repository boundaries

- **Numou Core (andalus-ai/numu):** tenant context, shared identifiers/primitives, event and runtime infrastructure. No door, credential or physical-access policy ownership.
- **numou-identity:** canonical person, party, organization identity and contact data. Access stores stable references and optional bounded projections only.
- **numou-security:** operator/service authentication, secrets and authorization to administer this capability. It does not decide whether a physical credential may open a door.
- **numou-workforce:** employee/worker lifecycle and employment assignments. Access reacts to authorized lifecycle contracts; it does not infer employment from a badge.
- **numou-customer:** resident/customer/guest lifecycle where applicable. Optional integration.
- **numou-workflow:** approval orchestration where a process requires approval. Workflow does not own access policy evaluation.
- **numou-notification:** notifications and delivery. Notification failure must not silently alter a physical access decision.
- **numou-history:** historical integrity integration where appropriate. This repository still owns correctness and publication of its access facts.
- **numou-mobility:** optional mobile experience integration. Mobile app identity does not replace credential validation.

## Dependency policy

Every cross-repository dependency requires a demonstrated use case, documented public contract and supported version, tenant and authorization semantics, failure/timeout/compatibility behavior, and a test proving the integration boundary.

Prefer an optional integration adapter over making every consumer depend on all adjacent capabilities.