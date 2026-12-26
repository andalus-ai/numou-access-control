# Numou Access Control

Numou Access Control is the physical access-control capability for the Numou ecosystem. It models facilities, spaces, access points, credentials, policies, authorization decisions, access devices, controllers and auditable access events.

It is designed for standalone deployments, modular monoliths and distributed applications. It is not an ERP-only feature and does not replace Numou Identity or Numou Security.

## Status

**Milestone:** M1.28 — Transactional inbound session-gate integration (built on M1.20–M1.27).  
**Implementation status:** Device enrollment contracts, tenant-scoped PostgreSQL challenge/trust persistence, crypto adapter contracts and authenticated transport-session binding are implemented in the preceding milestones. M1.24 adds a mandatory application gate that binds each controller/sensor event source to the live authenticated peer before inbox access. M1.25 adds tenant-scoped PostgreSQL persistence for canonical device registrations and resolves each session against the exact stored key generation. M1.26 adds proof-verified atomic key rotation, compare-and-set suspension/resumption/revocation and append-only lifecycle audit. M1.27 adds transaction-bound per-event revalidation against the current device and exact key generation, with PostgreSQL row locks to serialize event effects against suspension/revocation. M1.28 wires the verified session and live channel binding through authenticated ingress into the JDBC event transaction, so the trust gate, host event effect and shared inbox completion commit or roll back together. Host TLS/mTLS, KMS/nonce custody, controller protocol adapters and production deployment verification remain deployment responsibilities.

## Ownership

| Concern | Owner |
|---|---|
| Shared runtime, tenancy primitives and framework facilities | [Numou Core](https://github.com/andalus-ai/numu) |
| People, organizations and canonical identity references | [numou-identity](https://github.com/andalus-ai/numou-identity) |
| Digital authentication, application authorization and security primitives | [numou-security](https://github.com/andalus-ai/numou-security) |
| Employment, worker lifecycle, shifts and assignments | [numou-workforce](https://github.com/andalus-ai/numou-workforce) |
| Physical spaces, access points, credentials, physical access policy and decisions, devices, controllers and access history | **This repository** |

This repository owns physical access decisions. It must not create a second person directory, general-purpose identity provider, workforce system or application RBAC engine.

## Start here

- [Agent and contributor instructions](AGENTS.md)
- [Architecture overview](docs/architecture/OVERVIEW.md)
- [Capability map and module boundaries](docs/architecture/CAPABILITY-MAP.md)
- [Domain model](docs/architecture/DOMAIN-MODEL.md)
- [Ecosystem integration contracts](docs/architecture/INTEGRATION-CONTRACTS.md)
- [Security and privacy baseline](docs/security/SECURITY-AND-PRIVACY.md)
- [M0 acceptance criteria](docs/roadmap/M0-REPOSITORY-FOUNDATION.md)
- [M1.1 — Ecosystem principal and authorization boundary](docs/roadmap/M1.1-ECOSYSTEM-PRINCIPAL-AND-AUTHORIZATION.md)
- [M1.2 — Public contract and group ownership audit](docs/roadmap/M1.2-PUBLIC-CONTRACT-AND-GROUP-OWNERSHIP-AUDIT.md)
- [M1.9 — Explicit evaluation context and fail-closed scope resolution](docs/roadmap/M1.9-EXPLICIT-EVALUATION-CONTEXT.md)
- [M1.10 — Decision audit and provenance](docs/roadmap/M1.10-DECISION-AUDIT-AND-PROVENANCE.md)
- [M1.11 — Actuation and physical observation lifecycle](docs/roadmap/M1.11-ACTUATION-AND-PHYSICAL-OBSERVATION-LIFECYCLE.md)
- [M1.12 — Versioned events and reliability integration](docs/roadmap/M1.12-VERSIONED-EVENTS-AND-RELIABILITY-INTEGRATION.md)
- [M1.13 — Application decision orchestration](docs/roadmap/M1.13-APPLICATION-DECISION-ORCHESTRATION.md)
- [M1.14 — PostgreSQL audit persistence and transactional idempotency](docs/roadmap/M1.14-POSTGRES-PERSISTENCE-AND-IDEMPOTENCY.md)\n- [M1.15 — Transactional outbox and event publication](docs/roadmap/M1.15-TRANSACTIONAL-OUTBOX-AND-EVENT-PUBLICATION.md)
- [M1.16 — Transactional inbound event processing](docs/roadmap/M1.16-TRANSACTIONAL-INBOUND-EVENT-PROCESSING.md)
- [M1.18 — Transaction-bound inbound processing](docs/roadmap/M1.18-TRANSACTION-BOUND-INBOUND-PROCESSING.md)
- [M1.19 — Trusted device identity and key lifecycle](docs/roadmap/M1.19-TRUSTED-DEVICE-IDENTITY-AND-KEY-LIFECYCLE.md)
- [M1.20 — Device enrollment and proof of possession](docs/roadmap/M1.20-DEVICE-ENROLLMENT-AND-PROOF-OF-POSSESSION.md)
- [M1.21 — PostgreSQL enrollment persistence](docs/roadmap/M1.21-POSTGRES-ENROLLMENT-PERSISTENCE.md)
- [M1.22 — Enrollment cryptographic adapters](docs/roadmap/M1.22-ENROLLMENT-CRYPTO-ADAPTERS.md)
- [M1.23 — Authenticated device sessions](docs/roadmap/M1.23-AUTHENTICATED-DEVICE-SESSIONS.md)
- [M1.24 — Authenticated inbound event gate](docs/roadmap/M1.24-AUTHENTICATED-INBOUND-DEVICE-EVENT-GATE.md)
- [M1.25 — Persistent device registry and trust-state resolution](docs/roadmap/M1.25-PERSISTENT-DEVICE-REGISTRY-AND-TRUST-STATE.md)
- [M1.26 — Atomic device key lifecycle](docs/roadmap/M1.26-ATOMIC-DEVICE-KEY-LIFECYCLE.md)
- [M1.27 — Device session revocation enforcement](docs/roadmap/M1.27-DEVICE-SESSION-REVOCATION-ENFORCEMENT.md)
- [M1.28 — Transactional inbound session-gate integration](docs/roadmap/M1.28-TRANSACTIONAL-INBOUND-SESSION-GATE-INTEGRATION.md)
- [ADR-0001: Physical access control ownership](docs/decisions/ADR-0001-physical-access-control-ownership.md)

## Core principles

1. Capability ownership: physical access invariants live here; adjacent capabilities are consumed through public contracts.
2. Identity references, not identity duplication: people and organizations are referenced by stable identifiers and tenant context.
3. Credential neutrality: cards, mobile credentials, QR/PIN and biometric verification are distinct credential methods behind explicit contracts.
4. Hardware isolation: vendor SDKs, protocols, readers, controllers and locks belong in adapters, never in the domain model.
5. Fail-safe behavior is policy-specific: offline and emergency behavior must be explicitly configured per site, door and risk class.
6. Auditable decisions: grants, denials, overrides, revocations, synchronization and device-state changes need attributable records.
7. Privacy by design: biometric templates should remain in appropriately protected systems where feasible; use opaque references and minimal verification assertions.
8. Deployment neutrality: business rules must not depend on whether the capability runs in-process or remotely.

## Planned capability areas

Facility and space topology; access points; credential lifecycle; access assignments; policy and decision engine; readers and controllers; device state; visitor access; access events and audit; monitoring; provider integrations; offline authorization and synchronization.

These are architectural capability areas, not a claim that implementation modules already exist.

## Development

Read AGENTS.md and the architecture documents before adding code. Inspect actual Numou Core and capability contracts before selecting dependencies or build versions. Reuse the shared event envelope, reliability ports, serializer, outbox schema, inbox and relay. Never add a capability-local outbox or relay. Do not invent artifact coordinates, APIs, protocols, device support or test results.

M0 deliberately establishes ownership and contracts before selecting a production build topology or implementing vendor integrations.
## Device trust boundary

AccessDevice remains the logical device registration and administrative lifecycle. DeviceTrustBinding represents one public-key identity generation for that device. It stores only an opaque external key reference and a public SHA-256 fingerprint; private keys, symmetric secrets, certificate blobs and biometric data stay outside this domain. A TRUSTED binding is necessary but not sufficient to accept an inbound event: a trusted adapter must verify the presented proof and bind it to trusted tenant/device scope. Persistence must make rotation and revocation atomic. No production event ingestion is enabled by this domain contract alone.

## Authenticated device ingestion

External controller and sensor transports must enter through `ProcessAuthenticatedAccessInboundEvent`, not the lower-level inbox processor. The gate authenticates the live connection, checks current tenant-scoped device/key trust state, binds the event's typed source-device identifier to the authenticated peer, and only then touches the shared inbox. The host still supplies the actual transport authenticator and trusted transactional event handlers; this library does not enable a production listener or claim hardware interoperability.
